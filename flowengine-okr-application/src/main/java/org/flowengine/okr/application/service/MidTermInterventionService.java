package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.enums.HealthCheckEnum;
import org.flowengine.okr.domain.enums.InterventionTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrChangeLogRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.application.support.OkrDataScopeApplier;
import org.flowengine.okr.application.support.OkrDataScopeResolver;
import org.flowengine.okr.domain.service.HealthChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 中期干预应用服务（方案 §4 M5，5 项：风险看板、第 6 周健康检查、三选一强制决策、留痕、升级）。
 *
 * <p>20261010-chenweihua：本服务是 OKR 从「被动记录」转向「主动纠偏」的那个点。
 * 没有它，OKR 只是一个更漂亮的表格——大家每周打卡，周期末发现全线未达成，
 * 然后复盘会上互相解释「当时就感觉不对」。中期干预的意义是把「当时就感觉不对」
 * 变成一个必须当场做的取舍。
 *
 * <p><b>为什么决策复用 change_log 而不新建表</b>：干预决策天然是「对某个 KR 的一次
 * 状态变更 + 一次留痕」，它没有独立的生命周期，也不会被单独查询之外的方式使用。
 * 新建一张 fe_okr_intervention 只会多一份需要维护的写路径，而查询需求
 * （「这个 KR 做过什么干预」）用 change_log 的 target_type + target_id 已完全覆盖。
 *
 * <p><b>如何识别「已决策」</b>：查 change_log 里 target_type='key_result'、
 * target_id=KR、field_name={@value #INTERVENTION_FIELD} 的记录。field_name 用固定值
 * 而非自由文本，正是为了让这个查询可靠——若靠 afterValue 里含某个词来判定，
 * 文案一改判定即失效，重复强制会静默复活。
 *
 * <p><b>测试桩友好</b>：本类只注入 domain 仓储端口，不依赖 infrastructure，
 * 也不注入 ChangeLogApplicationService（那样会形成应用服务间的环状依赖，
 * 且单测要构造完整链路）。留痕直接经仓储写入。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MidTermInterventionService {

    /**
     * 干预决策留痕的固定 fieldName。
     * 20261010-chenweihua：作为「已决策」查询的唯一判据，改动它等于让所有历史决策失效。
     */
    static final String INTERVENTION_FIELD = "intervention";

    private static final String TARGET_TYPE_KEY_RESULT = "key_result";
    private static final String KR_STATUS_ABANDONED = "abandoned";
    private static final String KR_STATUS_ACTIVE = "active";
    private static final int DAYS_PER_WEEK = 7;

    private final FeOkrCycleRepository cycleRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrChangeLogRepository changeLogRepository;
    private final org.flowengine.okr.domain.repository.FeOkrObjectiveRepository objectiveRepository;
    private final org.flowengine.okr.application.support.OkrDataScopeResolver dataScopeResolver;

    /**
     * KR 是否在当前可见范围内。
     *
     * <p>20261010-chenweihua（M10 接线）：干预决策记录含 <b>operatorName、
     * changeReason（为什么认定这个 KR 需要纠偏）</b>，是典型的「对人的判断」——
     * 哪个部门被点名、谁拍了板、理由是什么，这些内容跨部门可见性最低。
     *
     * <p>判定规则与其余链路字面一致：KR 自身部门优先，为空回退所属目标。
     */
    private boolean isKeyResultVisible(org.flowengine.okr.application.support.OkrDataScopeApplier scope,
                                       Long keyResultId) {
        if (keyResultId == null) {
            return false;
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            return false;
        }
        Long effectiveDept = kr.getDeptId();
        if (effectiveDept == null && kr.getObjectiveId() != null) {
            org.flowengine.okr.domain.entity.FeOkrObjective parent =
                    objectiveRepository.selectById(kr.getObjectiveId());
            effectiveDept = parent == null ? null : parent.getDeptId();
        }
        return scope.allowsDept(effectiveDept) || scope.allowsOwner(kr.getOwnerId());
    }

    /**
     * 扫描某周期中被判定为危险且尚未决策的 KR（风险看板的强制干预清单）。
     *
     * @param cycleId   周期主键
     * @param cycleWeek 第几周；为 null 时按当前周次推算
     * @return 待强制干预项；无则返回空列表
     */
    public List<InterventionItem> scanCritical(Long cycleId, Integer cycleWeek) {
        FeOkrCycle cycle = requireCycle(cycleId);
        // 归档周期只读：给历史周期发干预要求没有意义（也改不动）
        if (CycleStatusEnum.ARCHIVED.getCode().equals(cycle.getStatus())) {
            return List.of();
        }
        int totalWeeks = cycle.getWeekCount() == null ? 0 : cycle.getWeekCount();
        if (totalWeeks <= 0) {
            log.warn("周期 {} 未设置总周数，无法做健康检查", cycleId);
            return List.of();
        }
        int week = cycleWeek == null ? currentWeek(cycle) : cycleWeek;

        List<FeOkrKeyResult> krs = keyResultRepository.selectByCycleId(cycleId);
        if (krs.isEmpty()) {
            return List.of();
        }
        Set<Long> decided = decidedKeyResultIds(cycleId);

        List<InterventionItem> pending = new ArrayList<>();
        for (FeOkrKeyResult kr : krs) {
            if (kr.getOwnerId() == null) {
                // 无负责人：数据问题，先由管理侧修数据，不是干预事项
                continue;
            }
            if (decided.contains(kr.getId())) {
                // 已决策不重复强制：否则每次扫描都再弹一次，负责人只能机械地点同一个选项
                continue;
            }
            ConfidenceEnum confidence = ConfidenceEnum.ofCode(kr.getConfidence());
            HealthCheckEnum health = HealthChecker.check(kr.getProgress(), confidence, week, totalWeeks);
            if (health != HealthCheckEnum.CRITICAL) {
                continue;
            }
            pending.add(new InterventionItem(kr.getId(), kr.getTitle(), kr.getOwnerId(), kr.getDeptId(),
                    kr.getObjectiveId(), week, HealthChecker.expectedPercent(week, totalWeeks),
                    kr.getProgress(), health,
                    HealthChecker.reasons(kr.getProgress(), confidence, week, totalWeeks)));
        }
        return pending;
    }

    /**
     * 扫描指定周期当前周次的强制干预清单（定时任务 / 看板入口用）。
     */
    public List<InterventionItem> scanCriticalForCurrentCycle(Long cycleId) {
        return scanCritical(cycleId, null);
    }

    /**
     * 记录三选一强制决策。
     *
     * <p>20261010-chenweihua：三个动作在同一事务里完成——<b>改状态、写留痕</b>必须同生共死。
     * 只改状态不写留痕，复盘时看不到「为什么放弃」；只写留痕不改状态，
     * KR 表面上还活着但实际已不再推进，两个数据源互相矛盾。
     *
     * @param keyResultId KR 主键
     * @param type        决策类型（adjust_target / adjust_resource / abandon）
     * @param reason      决策原因（必填）
     * @param operatorId  操作人 id
     * @param operatorName 操作人姓名
     */
    @Transactional(rollbackFor = Exception.class)
    public void decide(Long keyResultId, InterventionTypeEnum type, String reason,
                       Long operatorId, String operatorName) {
        if (type == null) {
            throw new ServiceException("干预决策类型不能为空");
        }
        if (!StringUtils.hasText(reason)) {
            // 中期决策是复盘时最关键的材料（「当时为什么砍掉它」），无原因的决策等于没有决策
            throw new ServiceException("干预决策必须填写原因");
        }
        FeOkrKeyResult kr = requireKeyResult(keyResultId);
        if (findDecision(keyResultId).isPresent()) {
            // 不允许覆盖：第一次的取舍才是真实决策过程（改主意需要走新的流程留痕，而不是抹掉旧的）
            throw new ServiceException("该关键结果已完成干预决策，如需变更请通过目标调整流程");
        }

        String before = snapshot(kr);
        if (type.isTerminal()) {
            kr.setStatus(KR_STATUS_ABANDONED);
            kr.setConfidence(ConfidenceEnum.OFF_TRACK.getCode());
            keyResultRepository.update(kr);
        } else if (!StringUtils.hasText(kr.getStatus())) {
            // 调整目标/资源不改变状态语义，但若状态为空则补一个合理的进行中
            kr.setStatus(KR_STATUS_ACTIVE);
            keyResultRepository.update(kr);
        }

        FeOkrChangeLog entry = new FeOkrChangeLog();
        entry.setTargetType(TARGET_TYPE_KEY_RESULT);
        entry.setTargetId(keyResultId);
        entry.setCycleId(kr.getCycleId());
        entry.setAction(ChangeActionEnum.STATUS_CHANGE.getCode());
        entry.setFieldName(INTERVENTION_FIELD);
        entry.setBeforeValue(before);
        entry.setAfterValue(decisionSnapshot(type, kr));
        entry.setChangeReason(reason);
        entry.setOperatorId(operatorId);
        entry.setOperatorName(operatorName);
        entry.setDelFlag("0");
        entry.setCreateTime(LocalDateTime.now());
        changeLogRepository.insert(entry);
        log.info("KR {} 完成中期干预决策：{}", keyResultId, type.getCode());
    }

    /**
     * 查某 KR 的干预决策。
     *
     * @return 决策；未决策返回 {@link Optional#empty()}
     */
    public Optional<Decision> findDecision(Long keyResultId) {
        if (keyResultId == null) {
            return Optional.empty();
        }
        // M10 接线：越权探某个 KR 的决策时返回 empty 而非异常。
        // 与详情接口不同——这里 empty 是「本就没有决策」的正常语义，
        // 调用方（scanCritical 的已决策集合）本就把它当空处理，抛异常会打断整批扫描
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        if (!isKeyResultVisible(scope, keyResultId)) {
            return Optional.empty();
        }
        return changeLogRepository.selectByTarget(TARGET_TYPE_KEY_RESULT, keyResultId).stream()
                .filter(e -> INTERVENTION_FIELD.equals(e.getFieldName()))
                .findFirst()
                .map(e -> new Decision(keyResultId,
                        InterventionTypeEnum.ofCode(extractType(e.getAfterValue())),
                        e.getChangeReason(), e.getOperatorId(), e.getOperatorName(), e.getCreateTime()));
    }

    /** 查某周期的全部干预决策（周期级审计 / 复盘用） */
    public List<Decision> listDecisionsByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        // M10 接线：周期级审计会把全公司被干预的 KR 铺成一张榜，
        // 必须只保留当前身份可见的那些，否则等于把「哪个部门绩效被点名」公示出去
        OkrDataScopeApplier scope = dataScopeResolver.applierDefault();
        List<Decision> decisions = new ArrayList<>();
        for (FeOkrChangeLog e : changeLogRepository.selectByCycleId(cycleId)) {
            if (!TARGET_TYPE_KEY_RESULT.equals(e.getTargetType())
                    || !INTERVENTION_FIELD.equals(e.getFieldName())) {
                continue;
            }
            if (!isKeyResultVisible(scope, e.getTargetId())) {
                continue;
            }
            decisions.add(new Decision(e.getTargetId(),
                    InterventionTypeEnum.ofCode(extractType(e.getAfterValue())),
                    e.getChangeReason(), e.getOperatorId(), e.getOperatorName(), e.getCreateTime()));
        }
        return decisions;
    }

    // ---------- 内部 ----------

    /** 已决策的 KR id 集合，一次查出避免 N+1 */
    private Set<Long> decidedKeyResultIds(Long cycleId) {
        Set<Long> decided = new HashSet<>();
        for (FeOkrChangeLog e : changeLogRepository.selectByCycleId(cycleId)) {
            if (TARGET_TYPE_KEY_RESULT.equals(e.getTargetType())
                    && INTERVENTION_FIELD.equals(e.getFieldName())
                    && e.getTargetId() != null) {
                decided.add(e.getTargetId());
            }
        }
        return decided;
    }

    /**
     * 由周期开始日推算今天属于第几周。
     * 20261010-chenweihua：与 CheckinReminderJob.currentWeek / CycleApplicationService.calcWeekCount
     * 保持同一 ceil 口径（此处用「天数/7 向上取整」表达），三处口径不一致会让
     * 「提醒的周次」与「健康检查的周次」差一，同一周出现互相矛盾的两个结论。
     */
    private int currentWeek(FeOkrCycle cycle) {
        LocalDate start = cycle.getStartDate();
        if (start == null) {
            return 1;
        }
        long days = ChronoUnit.DAYS.between(start, LocalDate.now()) + 1;
        if (days <= 0) {
            return 1;
        }
        return (int) Math.min((days + DAYS_PER_WEEK - 1) / DAYS_PER_WEEK,
                cycle.getWeekCount() == null ? Integer.MAX_VALUE : Math.max(1, cycle.getWeekCount()));
    }

    private FeOkrCycle requireCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("周期不存在或已删除");
        }
        return cycle;
    }

    private FeOkrKeyResult requireKeyResult(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        return kr;
    }

    private String snapshot(FeOkrKeyResult kr) {
        return "{\"status\":\"" + safe(kr.getStatus()) + "\",\"progress\":" + kr.getProgress() + "}";
    }

    private String decisionSnapshot(InterventionTypeEnum type, FeOkrKeyResult kr) {
        return "{\"intervention\":\"" + type.getCode() + "\",\"status\":\"" + safe(kr.getStatus()) + "\"}";
    }

    /** 从 afterValue JSON 里取 intervention 值；取不到返回 null（调用方按未知处理） */
    private String extractType(String afterValue) {
        if (afterValue == null) {
            return null;
        }
        // 刻意不做 JSON 解析：这里只认自己写进去的固定形状，引外部 JSON 解析器为一行取值不值得
        String marker = "\"intervention\":\"";
        int start = afterValue.indexOf(marker);
        if (start < 0) {
            return null;
        }
        int from = start + marker.length();
        int end = afterValue.indexOf('"', from);
        if (end < 0) {
            return null;
        }
        return afterValue.substring(from, end);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    /**
     * 待强制干预项。
     * 20261010-chenweihua：record 而非实体——这是一次扫描的产物，不落库，没有生命周期。
     * 带 reasons 是为了让看板直接可读，不必再逐个查库解释「为什么红」。
     */
    public record InterventionItem(Long keyResultId, String keyResultTitle, Long ownerId, Long deptId,
                                   Long objectiveId, Integer cycleWeek, Integer expectedProgress,
                                   Integer actualProgress, HealthCheckEnum health,
                                   List<String> reasons) {
    }

    /** 一次已落库的干预决策。 */
    public record Decision(Long keyResultId, InterventionTypeEnum type, String reason,
                           Long operatorId, String operatorName, LocalDateTime decideTime) {
    }
}
