package org.flowengine.dataquery.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.application.dto.ColumnVO;
import org.flowengine.dataquery.application.dto.OpenConfigVO;
import org.flowengine.dataquery.application.dto.QueryResultVO;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.domain.entity.DataQueryLog;
import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.domain.ports.DataQueryLogRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRowRepository;
import org.flowengine.dataquery.domain.ports.DataQueryUsageRepository;
import org.flowengine.dataquery.domain.ports.QueryRateLimiter;
import org.flowengine.dataquery.domain.rule.DataQueryRules;
import org.flowengine.dataquery.domain.value.QueryCondition;
import org.flowengine.dataquery.domain.value.QuerySubject;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 公开查询页应用服务（免登录）。
 *
 * <p>：本类不加事务，是刻意的 ——
 * 「次数用完 / 已过期 / 条件不全」这些拒绝路径要求日志必须留下（用户查不动时要能追查原因），
 * 一旦把这些异常包进事务，异常回滚会把刚写的日志一起抹掉。
 * 扣次数本身是一条带条件的 UPDATE，原子性由数据库行锁保证，不需要应用事务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataQueryOpenService {

    private final DataQueryRepository configRepository;
    private final DataQueryRowRepository rowRepository;
    private final DataQueryUsageRepository usageRepository;
    private final DataQueryLogRepository logRepository;
    private final QueryRateLimiter queryRateLimiter;

    /**
     * 首屏配置：停用 / 过期 / 需登录都以标记返回，不抛异常（页面要整页渲染锁定状态）。
     *
     * @param code   公开链接短码
     * @param userId 登录用户 id（未登录传 null）
     * @param ip     访问者 IP（匿名时用于算剩余次数）
     */
    public OpenConfigVO config(String code, Long userId, String ip) {
        DataQueryConfig config = load(code);
        QuerySubject subject = QuerySubject.of(userId, ip);
        Integer remaining = remaining(config, subject);
        return new OpenConfigVO(
                config.getSysName(),
                config.getLogoUrl(),
                config.getPromptText(),
                config.isEnabled(),
                DataQueryRules.isExpired(config.getDeadline(), LocalDateTime.now()),
                !config.isAnonymousAllowed() && userId == null,
                remaining,
                config.getQueryColumns().stream().map(ColumnVO::from).toList());
    }

    /**
     * 执行查询：条件全填 + 全部命中才返回数据，且有命中才扣次数。
     */
    public QueryResultVO query(String code, List<QueryCondition> conditions, Long userId, String ip) {
        long startMs = System.currentTimeMillis();
        DataQueryConfig config = load(code);
        QuerySubject subject = QuerySubject.of(userId, ip);

        if (!config.isEnabled()) {
            writeLog(config, subject, conditions, 0, false, DataQueryCodes.OUTCOME_DISABLED, startMs, ip);
            throw new ServiceException("该系统已停用", DataQueryCodes.DISABLED);
        }
        if (DataQueryRules.isExpired(config.getDeadline(), LocalDateTime.now())) {
            writeLog(config, subject, conditions, 0, false, DataQueryCodes.OUTCOME_EXPIRED, startMs, ip);
            throw new ServiceException("已过查询截止时间", DataQueryCodes.EXPIRED);
        }
        if (!config.isAnonymousAllowed() && userId == null) {
            writeLog(config, subject, conditions, 0, false, DataQueryCodes.OUTCOME_LOGIN_REQUIRED, startMs, ip);
            throw new ServiceException("该系统需要登录后才能查询", DataQueryCodes.LOGIN_REQUIRED);
        }
        if (userId == null && !queryRateLimiter.allow(ip)) {
            writeLog(config, subject, conditions, 0, false, DataQueryCodes.OUTCOME_TOO_FREQUENT, startMs, ip);
            throw new ServiceException("操作过于频繁，请稍后再试", DataQueryCodes.TOO_FREQUENT);
        }

        List<QueryCondition> ordered;
        try {
            // 单元格再长也不会超过这个量级；先挡住超长值，避免它同时进入 match_key、日志 JSONB 与索引
            DataQueryRules.requireConditionLengths(conditions);
            ordered = DataQueryRules.normalizeConditions(config.getQueryColumns(), conditions);
        } catch (ServiceException e) {
            writeLog(config, subject, conditions, 0, false, DataQueryCodes.OUTCOME_BAD_REQUEST, startMs, ip);
            throw e;
        }

        String matchKey = DataQueryRules.matchKeyOfConditions(ordered);
        List<DataQueryRow> matched = rowRepository.selectByMatchKey(
                config.getId(), matchKey, DataQueryCodes.MAX_RESULT_ROWS + 1);
        boolean truncated = matched.size() > DataQueryCodes.MAX_RESULT_ROWS;
        if (truncated) {
            matched = new ArrayList<>(matched.subList(0, DataQueryCodes.MAX_RESULT_ROWS));
        }

        if (matched.isEmpty()) {
            writeLog(config, subject, ordered, 0, false, DataQueryCodes.OUTCOME_NO_MATCH, startMs, ip);
            return new QueryResultVO(resultColumns(config), List.of(), 0, false, remaining(config, subject));
        }

        boolean deducted = false;
        if (!config.isUnlimitedQueries()) {
            usageRepository.ensureRow(config.getId(), subject.type(), subject.key());
            if (!usageRepository.tryIncrease(config.getId(), subject.type(), subject.key(), config.getQueryLimit())) {
                // 日志口径：resultCount 记「返回给访客的结果数」。次数用完这条请求虽然命中了行，
                // 但一行都没有返回，故记 0，避免日志里出现「命中 1 行却提示次数用完」的误解。
                writeLog(config, subject, ordered, 0, false,
                        DataQueryCodes.OUTCOME_LIMIT_EXCEEDED, startMs, ip);
                throw new ServiceException("查询次数已用完", DataQueryCodes.LIMIT_EXCEEDED);
            }
            deducted = true;
        }

        writeLog(config, subject, ordered, matched.size(), deducted,
                DataQueryCodes.OUTCOME_SUCCESS, startMs, ip);
        log.info("公开查询命中：code={}, rows={}, subject={}/{}", code, matched.size(), subject.type(), subject.key());

        return new QueryResultVO(
                resultColumns(config),
                DataQueryRules.projectRows(matched, config.getResultColumns()),
                matched.size(),
                truncated,
                remaining(config, subject));
    }

    // ------------------------------------------------------------------ 内部

    private DataQueryConfig load(String code) {
        String accessCode = DataQueryRules.resolveAccessCode(code);
        DataQueryConfig config = configRepository.selectByAccessCode(accessCode);
        if (config == null) {
            throw new ServiceException("查询系统不存在或已删除", DataQueryCodes.BAD_REQUEST);
        }
        return config;
    }

    private Integer remaining(DataQueryConfig config, QuerySubject subject) {
        if (config.isUnlimitedQueries()) {
            return null;
        }
        int used = usageRepository.getUsedCount(config.getId(), subject.type(), subject.key());
        return DataQueryRules.remaining(config.getQueryLimit(), used);
    }

    private List<ColumnVO> resultColumns(DataQueryConfig config) {
        return config.getResultColumns().stream().map(ColumnVO::from).toList();
    }

    private void writeLog(DataQueryConfig config, QuerySubject subject, List<QueryCondition> conditions,
                          int resultCount, boolean deducted, String outcome, long startMs, String ip) {
        try {
            logRepository.insert(new DataQueryLog()
                    .setQueryId(config.getId())
                    .setSubjectType(subject.type())
                    .setSubjectKey(subject.key())
                    .setConditions(DataQueryLog.sanitizeConditions(conditions))
                    .setResultCount(resultCount)
                    .setDeducted(deducted ? "1" : "0")
                    .setOutcome(outcome)
                    .setElapsedMs((int) (System.currentTimeMillis() - startMs))
                    .setIp(ip)
                    .setCreateTime(LocalDateTime.now()));
        } catch (Exception e) {
            // 日志写失败不能盖住业务结果：查询成不成功以数据与次数为准
            log.warn("写入查询日志失败：queryId={}, outcome={}", config.getId(), outcome, e);
        }
    }
}
