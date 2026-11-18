package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrInterviewCmd;
import org.flowengine.hr.application.talent.query.HrInterviewQuery;
import org.flowengine.hr.application.talent.service.HrInterviewApplicationService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

/**
 * 面试记录应用服务实现。
 * 20261117-chenweihua：排期门照 interview-schedule-modal.vue fieldsError（候选人/职位/面试官存在、
 * 轮次 1-3、时刻格式、地点必填）；契约 time 映射 interviewTime 列（time 为 SQL 类型名，
 * 照 B1 punchTime 先例），'yyyy-MM-dd HH:mm[:ss]' 归一化落 LocalDateTime。
 *
 * <p>update 状态机照 interview.vue INTERVIEW_TRANSITIONS（L35-40）：
 * 仅已排期可编辑排期（「仅已排期面试可编辑」）/登记评价（scheduled→done，evalError 评分行/评语门）；
 * done→passed/failed 终面裁决（状态-only）；passed/failed 终态冻结。remove 仅已排期可删。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动（终面与 Offer 自洽归 T5）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrInterviewApplicationService")
@RequiredArgsConstructor
public class HrInterviewApplicationServiceImpl implements HrInterviewApplicationService {

    private final HrInterviewRepository interviewRepository;
    private final HrCandidateRepository candidateRepository;
    private final HrJobPostingRepository jobPostingRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;

    private static final String FLAG_OFF = "0";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "面试不存在或已删除";
    private static final String STATUS_SCHEDULED = "scheduled";
    private static final String STATUS_DONE = "done";
    private static final String STATUS_PASSED = "passed";
    private static final String STATUS_FAILED = "failed";
    private static final List<String> STATUSES = List.of(STATUS_SCHEDULED, STATUS_DONE, STATUS_PASSED, STATUS_FAILED);
    /** 状态展示名（interview.vue STATUS_TEXT，终态拒绝文案消费） */
    private static final Map<String, String> STATUS_TEXT = Map.of(
            STATUS_SCHEDULED, "已排期", STATUS_DONE, "已完成", STATUS_PASSED, "已通过", STATUS_FAILED, "未通过");
    /** 时刻归一化（契约 time 'yyyy-MM-dd HH:mm:ss'，秒段可缺省，照 B1 normalizeDatetime 口径） */
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]");
    private static final DateTimeFormatter DATETIME_OUT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public PageResult<HrInterview> page(int pageNum, int pageSize, HrInterviewQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrInterview condition = new HrInterview();
        if (query != null) {
            condition.setCandidateId(query.getCandidateId());
            condition.setPostingId(query.getPostingId());
            condition.setInterviewerId(query.getInterviewerId());
            condition.setRound(query.getRound());
            condition.setStatus(query.getStatus());
        }
        return interviewRepository.selectPage(num, size, condition);
    }

    @Override
    public HrInterview detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrInterviewCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("面试信息不能为空");
        }
        requireReferences(cmd.getCandidateId(), cmd.getPostingId(), cmd.getInterviewerId());
        requireRound(cmd.getRound());
        LocalDateTime time = requireTime(cmd.getInterviewTime());
        if (StringUtils.isBlank(cmd.getLocation())) {
            throw new ServiceException("地点必填");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrInterview entity = new HrInterview();
        entity.setCandidateId(cmd.getCandidateId());
        entity.setPostingId(cmd.getPostingId());
        entity.setRound(cmd.getRound());
        entity.setInterviewerId(cmd.getInterviewerId());
        entity.setInterviewTime(time);
        entity.setLocation(cmd.getLocation().trim());
        entity.setStatus(STATUS_SCHEDULED);
        // 未面评空数组 []（schema COMMENT 口径）
        entity.setScores(EMPTY_JSON_ARRAY);
        entity.setComment("");
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕归调用方成对写/T5 专用端点
        return interviewRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrInterviewCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("面试 id 不能为空");
        }
        HrInterview exist = requireExists(cmd.getId());
        String target = StringUtils.isNotBlank(cmd.getStatus()) ? cmd.getStatus() : exist.getStatus();
        if (!STATUSES.contains(target)) {
            throw new ServiceException("面试状态非法，应为 scheduled/done/passed/failed");
        }
        if (target.equals(exist.getStatus())) {
            // 排期编辑（interview.vue openEdit/saveSchedule：仅已排期面试可编辑）
            if (!STATUS_SCHEDULED.equals(exist.getStatus())) {
                throw new ServiceException("仅已排期面试可编辑");
            }
            mergeSchedule(exist, cmd);
        } else if (STATUS_DONE.equals(target)) {
            // 评价登记（saveEval：仅已排期面试可登记评价，scheduled→done）
            if (!STATUS_SCHEDULED.equals(exist.getStatus())) {
                throw new ServiceException("仅已排期面试可登记评价");
            }
            exist.setScores(validateScores(cmd.getScores()));
            if (StringUtils.isBlank(cmd.getComment())) {
                throw new ServiceException("评语必填");
            }
            exist.setComment(cmd.getComment().trim());
            exist.setStatus(STATUS_DONE);
        } else {
            // 终面裁决（interviewAction：done→passed/failed，状态-only；其余状态拒绝）
            if (!STATUS_DONE.equals(exist.getStatus())) {
                throw new ServiceException("面试状态「" + STATUS_TEXT.get(exist.getStatus()) + "」不允许该操作");
            }
            exist.setStatus(target);
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (interviewRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的面试");
        }
        // 状态门（interview.vue removeInterview：仅已排期面试可删除）：任一越权即整批拒绝
        for (Long id : ids) {
            HrInterview exist = requireExists(id);
            if (!STATUS_SCHEDULED.equals(exist.getStatus())) {
                throw new ServiceException("仅已排期面试可删除");
            }
        }
        interviewRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrInterview requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("面试 id 不能为空");
        }
        HrInterview exist = interviewRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 排期编辑合并：入参非 null 覆盖现值后整体重校（引用存在性/轮次/时刻/地点） */
    private void mergeSchedule(HrInterview exist, HrInterviewCmd cmd) {
        Long candidateId = cmd.getCandidateId() != null ? cmd.getCandidateId() : exist.getCandidateId();
        Long postingId = cmd.getPostingId() != null ? cmd.getPostingId() : exist.getPostingId();
        Long interviewerId = cmd.getInterviewerId() != null ? cmd.getInterviewerId() : exist.getInterviewerId();
        Integer round = cmd.getRound() != null ? cmd.getRound() : exist.getRound();
        String timeRaw = cmd.getInterviewTime() != null ? cmd.getInterviewTime()
                : (exist.getInterviewTime() == null ? null : exist.getInterviewTime().format(DATETIME_OUT));
        String location = cmd.getLocation() != null ? cmd.getLocation() : exist.getLocation();
        requireReferences(candidateId, postingId, interviewerId);
        requireRound(round);
        LocalDateTime time = requireTime(timeRaw);
        if (StringUtils.isBlank(location)) {
            throw new ServiceException("地点必填");
        }
        exist.setCandidateId(candidateId);
        exist.setPostingId(postingId);
        exist.setInterviewerId(interviewerId);
        exist.setRound(round);
        exist.setInterviewTime(time);
        exist.setLocation(location.trim());
    }

    /** 引用存在门（fieldsError：候选人不存在/职位不存在/面试官不存在——面试官走员工投影真源） */
    private void requireReferences(Long candidateId, Long postingId, Long interviewerId) {
        if (candidateId == null || candidateRepository.selectById(candidateId) == null) {
            throw new ServiceException("候选人不存在");
        }
        if (postingId == null || jobPostingRepository.selectById(postingId) == null) {
            throw new ServiceException("职位不存在");
        }
        if (interviewerId == null || employeeProjectionRepository.selectEmployeeByUserId(interviewerId) == null) {
            throw new ServiceException("面试官不存在");
        }
    }

    private void requireRound(Integer round) {
        if (round == null || round < 1 || round > 3) {
            throw new ServiceException("轮次须为 1-3");
        }
    }

    /** 时刻门（契约 time；date+clock 双门合并为组合时刻校验，空串/坏串拒） */
    private LocalDateTime requireTime(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("面试时刻须为有效时间（yyyy-MM-dd HH:mm）");
        }
        try {
            return LocalDateTime.parse(raw.trim(), DATETIME);
        } catch (DateTimeParseException e) {
            throw new ServiceException("面试时刻须为有效时间（yyyy-MM-dd HH:mm）");
        }
    }

    /** 评分行门（interview-eval-modal.vue evalError L37-46：至少一维/维度非空/得分 0-100），归一化回写 */
    private String validateScores(String scoresJson) {
        if (StringUtils.isBlank(scoresJson) || !JsonUtils.isJsonArray(scoresJson)) {
            throw new ServiceException("至少一条维度评分");
        }
        List<HrInterviewCmd.ScoreRow> rows = JsonUtils.parseArray(scoresJson, HrInterviewCmd.ScoreRow.class);
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("至少一条维度评分");
        }
        for (HrInterviewCmd.ScoreRow row : rows) {
            if (row == null || StringUtils.isBlank(row.getDimension())) {
                throw new ServiceException("评分维度必填");
            }
            BigDecimal score = row.getScore();
            if (score == null || score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(new BigDecimal("100")) > 0) {
                throw new ServiceException("得分须为 0-100 的数字");
            }
            row.setDimension(row.getDimension().trim());
        }
        return JsonUtils.toJsonString(rows);
    }
}
