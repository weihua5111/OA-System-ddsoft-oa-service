package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.OaTaskCheckItemCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskClosingReportDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskClosingReviewItemDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportReviewDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportStatVO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportVO;
import org.flowengine.oaproject.task.application.dto.OaTaskTeamSummaryVO;
import org.flowengine.oaproject.task.application.service.OaTaskCheckItemService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskReportService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTaskLog;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskReport;
import org.flowengine.oaproject.task.domain.model.CollabTaskReviewAction;
import org.flowengine.oaproject.task.domain.repository.CollabTaskLogStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskReportStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskReviewActionStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * OA任务汇报服务实现（B-P1-05 真持久化）
 *
 * <p>将原空壳实现落库到 collab_task_report，并新增上级批阅、整改转子任务/检查项、
 * 团队周报汇总能力。显式 bean 名 "oaProjectTaskReportServiceImpl" 用于和
 * org.flowengine.community.application 下同名 Impl 区分，避免 Bean 冲突。
 *
 * <p>：补结构化汇报字段落库、负责人结项汇报（含评价门槛）
 * 与参与人汇报统计，支撑任务详情的「参与人汇报 / 负责人结项」闭环。
 *
 */
@Slf4j
@Service("oaProjectTaskReportServiceImpl")
public class OaTaskReportServiceImpl implements OaTaskReportService {

    /** 未批阅 */
    private static final int REVIEW_NONE = 0;
    /** 已批阅 */
    private static final int REVIEW_DONE = 1;
    /** 参与人汇报 */
    private static final String CATEGORY_MEMBER = "MEMBER";
    /** 负责人（结项）汇报 */
    private static final String CATEGORY_OWNER = "OWNER";
    /** 未完成任务 */
    private static final int FINISHED_NO = 0;
    /** 已完成任务 */
    private static final int FINISHED_YES = 1;

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CollabTaskReportStorePort reportPort;
    /**
     * 整改转检查项不再自己 insert collab_task_checklist，
     * 改调检查事项服务，保证「必须关联直接子任务」这条约束只有一处实现。
     */
    private final OaTaskCheckItemService checkItemService;
    private final CollabTaskReviewActionStorePort reviewActionPort;
    /** 结项需读任务成员/到期时间并回写状态，故直接依赖任务主表 */
    private final CollabTaskStorePort taskPort;
    private final CollabTaskLogStorePort logPort;
    private final OaTaskLogService taskLogService;

    public OaTaskReportServiceImpl(CollabTaskReportStorePort reportPort,
                                   OaTaskCheckItemService checkItemService,
                                   CollabTaskReviewActionStorePort reviewActionPort,
                                   CollabTaskStorePort taskPort,
                                   CollabTaskLogStorePort logPort,
                                   OaTaskLogService taskLogService) {
        this.reportPort = reportPort;
        this.checkItemService = checkItemService;
        this.reviewActionPort = reviewActionPort;
        this.taskPort = taskPort;
        this.logPort = logPort;
        this.taskLogService = taskLogService;
    }

    @Override
    public List<OaTaskReportVO> getReportList(Long taskId) {
        return reportPort.selectList(new QueryWrapper<CollabTaskReport>()
                        .eq("task_id", taskId)
                        .orderByDesc("create_time"))
                .stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public List<OaTaskReportVO> getReportListByOrderId(String orderId) {
        if (!StringUtils.hasText(orderId)) {
            return List.of();
        }
        try {
            Long taskId = Long.valueOf(orderId.trim());
            return getReportList(taskId);
        } catch (NumberFormatException e) {
            return List.of();
        }
    }

    @Override
    public List<OaTaskReportVO> getReportListByUserId(Long userId) {
        return reportPort.selectList(new QueryWrapper<CollabTaskReport>()
                        .eq("create_by", userId)
                        .orderByDesc("create_time"))
                .stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public IPage<OaTaskReportVO> getReportPage(Long taskId, int pageNo, int pageSize) {
        long total = reportPort.selectCount(new QueryWrapper<CollabTaskReport>()
                .eq("task_id", taskId));
        Page<OaTaskReportVO> page = new Page<>(pageNo, pageSize, total);
        List<CollabTaskReport> rows = reportPort.selectList(new QueryWrapper<CollabTaskReport>()
                .eq("task_id", taskId)
                .orderByDesc("create_time")
                .last("LIMIT " + pageSize + " OFFSET " + (long) (pageNo - 1) * pageSize));
        page.setRecords(rows.stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList()));
        return page;
    }

    @Override
    public OaTaskReportVO getReportDetail(Long id) {
        CollabTaskReport po = getOrNull(id);
        return po == null ? null : toVO(po);
    }

    @Override
    public Long createReport(OaTaskReportCreateDTO dto, Long userId, String userName) {
        CollabTaskReport po = reportPort.create();
        po.setTaskId(dto.taskId());
        po.setReportType(StringUtils.hasText(dto.reportType()) ? dto.reportType() : "daily");
        po.setWorkDate(StringUtils.hasText(dto.workDate()) ? dto.workDate() : LocalDate.now().toString());
        po.setContent(dto.content());
        po.setWorkItems(dto.workItems());
        po.setFinished(dto.finished());
        po.setFinishProgress(dto.finishProgress());
        po.setActualHours(dto.actualHours());
        po.setProblems(dto.problems());
        po.setSolutions(dto.solutions());
        po.setSupports(dto.supports());
        po.setNextPlan(dto.nextPlan());
        // 参与人汇报默认归属 MEMBER，由负责人结项时统一评价
        po.setReportCategory(CATEGORY_MEMBER);
        po.setSubmitterName(userName);
        po.setReviewStatus(REVIEW_NONE);
        po.setCreateBy(userId);
        reportPort.insert(po);
        log.info("[OaTaskReportService] 创建汇报, taskId={}, id={}", dto.taskId(), po.getId());
        // 补操作日志：提交汇报
        taskLogService.record(dto.taskId(), "report", "提交汇报", null, po.getReportType(), userId, userName);
        return po.getId();
    }

    /**
     * 改用 LambdaUpdateWrapper 显式 set，
     * 因为 updateById 默认忽略 null，参与人清空「遇到的问题」等字段时会出现旧数据残留。
     */
    @Override
    public void updateReport(Long id, OaTaskReportCreateDTO dto, Long userId) {
        CollabTaskReport po = getOrNull(id);
        if (po == null) {
            throw new ServiceException("汇报不存在: id=" + id);
        }
        reportPort.update(null, new UpdateWrapper<CollabTaskReport>()
                .eq("id", id)
                .set("content", dto.content())
                .set("work_items", dto.workItems())
                .set("finished", dto.finished())
                .set("finish_progress", dto.finishProgress())
                .set("actual_hours", dto.actualHours())
                .set("problems", dto.problems())
                .set("solutions", dto.solutions())
                .set("supports", dto.supports())
                .set("next_plan", dto.nextPlan())
                // 修改后回到未批阅状态，需重新批阅
                .set("review_status", REVIEW_NONE)
                .set("review_approved", null)
                .set("reviewer_id", null)
                .set("reviewer_name", null)
                .set("review_time", null));
        // 补操作日志：编辑汇报
        taskLogService.record(po.getTaskId(), "report", "编辑汇报", null, dto.content(),
                userId, LoginHelper.getUsername());
    }

    @Override
    public void deleteReport(Long id, Long userId) {
        CollabTaskReport po = getOrNull(id);
        if (po == null) {
            return;
        }
        reportPort.deleteById(id);
        // 补操作日志：删除汇报
        taskLogService.record(po.getTaskId(), "report", "删除汇报", po.getContent(), null,
                userId, LoginHelper.getUsername());
    }

    @Override
    public void likeReport(Long id) {
        // 点赞量未建模；留空实现，避免破坏既有接口契约
        log.info("[OaTaskReportService] 点赞汇报, id={}", id);
        // 补操作日志：点赞汇报（操作人取登录态）
        CollabTaskReport po = getOrNull(id);
        if (po != null) {
            taskLogService.record(po.getTaskId(), "report", "点赞汇报", null, null,
                    LoginHelper.getUserId(), LoginHelper.getUsername());
        }
    }

    @Override
    public List<OaTaskReportVO> getMyReports(Long userId) {
        return getReportListByUserId(userId);
    }

    @Override
    public void reviewReport(Long id, OaTaskReportReviewDTO dto, Long reviewerId, String reviewerName) {
        CollabTaskReport po = getOrNull(id);
        if (po == null) {
            throw new ServiceException("汇报不存在: id=" + id);
        }
        po.setReviewStatus(REVIEW_DONE);
        po.setReviewApproved(Boolean.TRUE.equals(dto.approved()) ? FINISHED_YES : FINISHED_NO);
        po.setReviewComment(dto.reviewComment());
        po.setReviewerId(reviewerId);
        po.setReviewerName(reviewerName);
        po.setReviewTime(LocalDateTime.now());
        reportPort.updateById(po);
        // 补操作日志：审核汇报
        taskLogService.record(po.getTaskId(), "report", "审核汇报", null,
                Boolean.TRUE.equals(dto.approved()) ? "认可" : "不认可", reviewerId, reviewerName);
    }

    @Override
    public Long convertToChecklist(Long reportId, String content, Long subTaskId, Long userId) {
        if (!StringUtils.hasText(content)) {
            throw new ServiceException("整改要求不能为空");
        }
        CollabTaskReport po = getOrNull(reportId);
        if (po == null) {
            throw new ServiceException("汇报不存在: reportId=" + reportId);
        }
        // 复用检查事项服务：内部会校验 subTaskId 必须是该任务的直接子任务，
        // 并统一处理排序、默认周期与下次检查日，避免与 /checklist/add 行为分叉
        Long itemId = checkItemService.addCheckItem(new OaTaskCheckItemCreateDTO(
                po.getTaskId(), content, subTaskId, null, null, null, null), userId);
        // 记录整改动作（闭环留痕）
        CollabTaskReviewAction action = reviewActionPort.create();
        action.setReportId(reportId);
        action.setTaskId(po.getTaskId());
        action.setActionType("checklist");
        action.setTargetId(itemId);
        action.setContent(content);
        action.setCreateBy(userId);
        reviewActionPort.insert(action);
        // 补操作日志：汇报转任务（整改转检查项）
        taskLogService.record(po.getTaskId(), "report", "汇报转任务", null, content,
                userId, LoginHelper.getUsername());
        return itemId;
    }

    @Override
    public List<OaTaskTeamSummaryVO> teamSummary(String workDatePrefix, int limit) {
        QueryWrapper<CollabTaskReport> wrapper = new QueryWrapper<CollabTaskReport>()
                .like(StringUtils.hasText(workDatePrefix), "work_date", workDatePrefix)
                .orderByDesc("create_time")
                .last(limit > 0 ? "LIMIT " + limit : "");
        List<CollabTaskReport> rows = reportPort.selectList(wrapper);
        // 按 (汇报人, 归属周期) 分组
        Map<String, List<CollabTaskReport>> groups = rows.stream().collect(
                Collectors.groupingBy(r -> groupKey(r.getCreateBy(), r.getWorkDate()), LinkedHashMap::new,
                        Collectors.toList()));
        List<OaTaskTeamSummaryVO> result = new ArrayList<>();
        groups.forEach((key, list) -> {
            CollabTaskReport first = list.get(0);
            long reviewed = list.stream().filter(r -> r.getReviewStatus() != null && r.getReviewStatus() == REVIEW_DONE).count();
            result.add(new OaTaskTeamSummaryVO(
                    first.getCreateBy(),
                    null,
                    first.getWorkDate(),
                    list.size(),
                    reviewed,
                    list.stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList())
            ));
        });
        return result;
    }

    // ==================== 20261023 结项汇报与参与人统计 ====================

    /**
     * 负责人结项汇报。
     *
     * <p>评价门槛先于任何写操作执行，保证「有未评价汇报」时整个事务不落库；
     * 结项标记完成直接写主表而不调 OaTaskService#updateTaskStatus，
     * 因为状态机禁止 进行中(3) → 已完成(6)，而负责人结项是权威标记，不受流转矩阵约束。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitClosingReport(OaTaskClosingReportDTO dto, Long userId, String userName) {
        CollabTask task = taskPort.selectById(dto.taskId());
        if (task == null) {
            throw new ServiceException("任务不存在: id=" + dto.taskId());
        }
        if (!Objects.equals(task.getOwnerId(), userId)) {
            throw new ServiceException("只有任务负责人可以提交结项汇报");
        }

        List<CollabTaskReport> memberReports = reportPort.selectList(
                new QueryWrapper<CollabTaskReport>()
                        .eq("task_id", dto.taskId())
                        .eq("report_category", CATEGORY_MEMBER)
                        .orderByDesc("create_time"));

        // 门槛：本次提交中补齐的评价 + 历史已评价的，必须覆盖全部参与人汇报
        Map<Long, OaTaskClosingReviewItemDTO> reviewMap = new LinkedHashMap<>();
        if (dto.reviews() != null) {
            for (OaTaskClosingReviewItemDTO item : dto.reviews()) {
                if (item != null && item.reportId() != null) {
                    reviewMap.put(item.reportId(), item);
                }
            }
        }
        List<Long> unreviewed = memberReports.stream()
                .filter(r -> r.getReviewApproved() == null && !reviewMap.containsKey(r.getId()))
                .map(CollabTaskReport::getId)
                .collect(Collectors.toList());
        if (!unreviewed.isEmpty()) {
            throw new ServiceException("还有 " + unreviewed.size() + " 条参与人汇报未评价，请逐条填写是否认可及理由后再结项");
        }

        LocalDateTime now = LocalDateTime.now();
        // 落评价（本次携带的才覆盖，历史已评价的保持原样）
        reviewMap.forEach((reportId, item) -> {
            CollabTaskReport target = memberReports.stream()
                    .filter(r -> r.getId().equals(reportId)).findFirst().orElse(null);
            if (target == null) {
                throw new ServiceException("评价的汇报不属于本任务: id=" + reportId);
            }
            reportPort.update(null, new UpdateWrapper<CollabTaskReport>()
                    .eq("id", reportId)
                    .set("review_status", REVIEW_DONE)
                    .set("review_approved",
                            Boolean.TRUE.equals(item.approved()) ? FINISHED_YES : FINISHED_NO)
                    .set("review_comment", item.reviewComment())
                    .set("reviewer_id", userId)
                    .set("reviewer_name", userName)
                    .set("review_time", now));
        });

        // 落负责人结项汇报本体
        CollabTaskReport owner = reportPort.create();
        owner.setTaskId(dto.taskId());
        owner.setReportType("closing");
        owner.setWorkDate(LocalDate.now().toString());
        owner.setContent(dto.content());
        owner.setFinished(dto.finished());
        owner.setFinishProgress(dto.progress());
        owner.setReportCategory(CATEGORY_OWNER);
        owner.setSubmitterName(userName);
        // 负责人的结项汇报不需要再被评价
        owner.setReviewStatus(REVIEW_DONE);
        owner.setReviewApproved(dto.finished() != null && dto.finished() == FINISHED_YES ? FINISHED_YES : FINISHED_NO);
        owner.setReviewerId(userId);
        owner.setReviewerName(userName);
        owner.setReviewTime(now);
        owner.setCreateBy(userId);
        reportPort.insert(owner);

        Integer beforeStatus = task.getStatus();
        if (dto.finished() != null && dto.finished() == FINISHED_YES) {
            CollabTask update = taskPort.create();
            update.setId(task.getId());
            update.setStatus(OaTaskStatus.COMPLETED);
            update.setProgress(100);
            update.setCompleteTime(now);
            update.setActualEnd(now);
            update.setUpdateBy(userId);
            update.setUpdateTime(now);
            taskPort.updateById(update);
            writeStatusLog(dto.taskId(), "负责人结项", OaTaskStatus.nameOf(beforeStatus),
                    OaTaskStatus.nameOf(OaTaskStatus.COMPLETED), userId, userName);
        } else if (dto.progress() != null) {
            CollabTask update = taskPort.create();
            update.setId(task.getId());
            update.setProgress(dto.progress());
            update.setUpdateBy(userId);
            update.setUpdateTime(now);
            taskPort.updateById(update);
        }

        log.info("[OaTaskReportService] 结项汇报, taskId={}, finished={}, id={}",
                dto.taskId(), dto.finished(), owner.getId());
        return owner.getId();
    }

    @Override
    public List<OaTaskReportStatVO> getMemberReportStats(Long taskId) {
        CollabTask task = taskPort.selectById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在: id=" + taskId);
        }
        // 成员全集 = 负责人 + 参与人（去重、保持顺序），保证无人汇报时前端也能列出全员
        Set<Long> memberIds = new LinkedHashSet<>();
        if (task.getOwnerId() != null) {
            memberIds.add(task.getOwnerId());
        }
        memberIds.addAll(TaskConverter.toLongList(task.getParticipantIds()));

        List<CollabTaskReport> memberReports = reportPort.selectList(
                new QueryWrapper<CollabTaskReport>()
                        .eq("task_id", taskId)
                        .eq("report_category", CATEGORY_MEMBER)
                        .orderByDesc("create_time"));

        Map<Long, List<CollabTaskReport>> byUser = memberReports.stream()
                .filter(r -> r.getCreateBy() != null)
                .collect(Collectors.groupingBy(CollabTaskReport::getCreateBy, LinkedHashMap::new,
                        Collectors.toList()));

        boolean overdueBase = isOverdue(task);
        List<OaTaskReportStatVO> result = new ArrayList<>(memberIds.size());
        for (Long uid : memberIds) {
            List<CollabTaskReport> list = byUser.getOrDefault(uid, List.of());
            CollabTaskReport latest = list.isEmpty() ? null : list.get(0);
            int unreviewed = (int) list.stream().filter(r -> r.getReviewApproved() == null).count();
            result.add(new OaTaskReportStatVO(
                    uid,
                    latest == null ? null : latest.getSubmitterName(),
                    Objects.equals(uid, task.getOwnerId()) ? "OWNER" : "PARTICIPANT",
                    list.size(),
                    !list.isEmpty(),
                    latest == null ? null : formatDateTime(latest.getCreateTime()),
                    latest == null ? null : latest.getFinished(),
                    latest == null ? null : latest.getFinishProgress(),
                    overdueBase,
                    unreviewed
            ));
        }
        // 兜底：历史上参与人已被移出任务但仍有汇报记录，不能漏展示
        byUser.forEach((uid, list) -> {
            if (memberIds.contains(uid)) {
                return;
            }
            CollabTaskReport latest = list.get(0);
            int unreviewed = (int) list.stream().filter(r -> r.getReviewApproved() == null).count();
            result.add(new OaTaskReportStatVO(uid, latest.getSubmitterName(), "PARTICIPANT", list.size(),
                    true, formatDateTime(latest.getCreateTime()), latest.getFinished(),
                    latest.getFinishProgress(), overdueBase, unreviewed));
        });
        return result;
    }

    /**
     * 任务是否超时：已过计划结束日或到期日，且尚未完成/关闭。
     * 完成态不再判超时，避免结项后仍标红。
     */
    private boolean isOverdue(CollabTask task) {
        Integer status = task.getStatus();
        if (Objects.equals(status, OaTaskStatus.COMPLETED) || Objects.equals(status, OaTaskStatus.CLOSED)
                || Objects.equals(status, OaTaskStatus.CANCELLED)) {
            return false;
        }
        LocalDateTime deadline = task.getPlanEnd() != null ? task.getPlanEnd() : task.getDueDate();
        return deadline != null && deadline.isBefore(LocalDateTime.now());
    }

    private void writeStatusLog(Long taskId, String desc, String before, String after,
                                Long operatorId, String operatorName) {
        CollabTaskLog entity = logPort.create();
        entity.setTaskId(taskId);
        entity.setActionType("status");
        entity.setActionDesc(desc);
        entity.setBeforeValue(before);
        entity.setAfterValue(after);
        entity.setOperatorId(operatorId);
        entity.setOperatorName(operatorName);
        entity.setCreateTime(LocalDateTime.now());
        logPort.insert(entity);
    }

    private String groupKey(Long createBy, String workDate) {
        return (createBy == null ? "0" : createBy) + "#" + (workDate == null ? "" : workDate);
    }

    private CollabTaskReport getOrNull(Long id) {
        return id == null ? null : reportPort.selectById(id);
    }

    private static String formatDateTime(LocalDateTime time) {
        return time == null ? null : DT.format(time);
    }

    private static OaTaskReportVO toVO(CollabTaskReport po) {
        String submitterName = po.getSubmitterName();
        OaTaskReportVO.TaskMemberVO member =
                new OaTaskReportVO.TaskMemberVO(po.getCreateBy(), submitterName, null);
        Boolean reviewApproved = po.getReviewApproved() == null
                ? null : po.getReviewApproved() == FINISHED_YES;
        return new OaTaskReportVO(
                po.getId(),
                po.getTaskId(),
                member,
                po.getReportType(),
                po.getReviewStatus() != null && po.getReviewStatus() == REVIEW_DONE ? "已批阅" : "未批阅",
                po.getWorkDate(),
                po.getContent(),
                po.getActualHours(),
                List.of(),
                formatDateTime(po.getCreateTime()),
                po.getTaskId(),
                po.getCreateBy(),
                submitterName,
                po.getReportCategory(),
                po.getContent(),
                po.getWorkItems(),
                po.getFinished(),
                po.getFinishProgress(),
                po.getActualHours(),
                po.getProblems(),
                po.getSolutions(),
                po.getSupports(),
                po.getNextPlan(),
                reviewApproved != null,
                reviewApproved,
                po.getReviewComment(),
                po.getReviewerId(),
                po.getReviewerName(),
                formatDateTime(po.getReviewTime())
        );
    }
}
