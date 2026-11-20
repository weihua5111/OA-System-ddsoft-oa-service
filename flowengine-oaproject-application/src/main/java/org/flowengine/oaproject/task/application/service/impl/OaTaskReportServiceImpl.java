package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskLogPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReportPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReviewActionPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskLogMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReportMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReviewActionMapper;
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
 * <p>20261023-chenweihua：补结构化汇报字段落库、负责人结项汇报（含评价门槛）
 * 与参与人汇报统计，支撑任务详情的「参与人汇报 / 负责人结项」闭环。
 *
 * @author 陈伟华
 * @since JDK 25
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

    private final CollabTaskReportMapper reportMapper;
    /**
     * 20261023-chenweihua：整改转检查项不再自己 insert collab_task_checklist，
     * 改调检查事项服务，保证「必须关联直接子任务」这条约束只有一处实现。
     */
    private final OaTaskCheckItemService checkItemService;
    private final CollabTaskReviewActionMapper reviewActionMapper;
    /** 20261023-chenweihua：结项需读任务成员/到期时间并回写状态，故直接依赖任务主表 */
    private final CollabTaskMapper taskMapper;
    private final CollabTaskLogMapper logMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskReportServiceImpl(CollabTaskReportMapper reportMapper,
                                   OaTaskCheckItemService checkItemService,
                                   CollabTaskReviewActionMapper reviewActionMapper,
                                   CollabTaskMapper taskMapper,
                                   CollabTaskLogMapper logMapper,
                                   OaTaskLogService taskLogService) {
        this.reportMapper = reportMapper;
        this.checkItemService = checkItemService;
        this.reviewActionMapper = reviewActionMapper;
        this.taskMapper = taskMapper;
        this.logMapper = logMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    public List<OaTaskReportVO> getReportList(Long taskId) {
        return reportMapper.selectList(new LambdaQueryWrapper<CollabTaskReportPO>()
                        .eq(CollabTaskReportPO::getTaskId, taskId)
                        .orderByDesc(CollabTaskReportPO::getCreateTime))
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
        return reportMapper.selectList(new LambdaQueryWrapper<CollabTaskReportPO>()
                        .eq(CollabTaskReportPO::getCreateBy, userId)
                        .orderByDesc(CollabTaskReportPO::getCreateTime))
                .stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    public IPage<OaTaskReportVO> getReportPage(Long taskId, int pageNo, int pageSize) {
        long total = reportMapper.selectCount(new LambdaQueryWrapper<CollabTaskReportPO>()
                .eq(CollabTaskReportPO::getTaskId, taskId));
        Page<OaTaskReportVO> page = new Page<>(pageNo, pageSize, total);
        List<CollabTaskReportPO> rows = reportMapper.selectList(new LambdaQueryWrapper<CollabTaskReportPO>()
                .eq(CollabTaskReportPO::getTaskId, taskId)
                .orderByDesc(CollabTaskReportPO::getCreateTime)
                .last("LIMIT " + pageSize + " OFFSET " + (long) (pageNo - 1) * pageSize));
        page.setRecords(rows.stream().map(OaTaskReportServiceImpl::toVO).collect(Collectors.toList()));
        return page;
    }

    @Override
    public OaTaskReportVO getReportDetail(Long id) {
        CollabTaskReportPO po = getOrNull(id);
        return po == null ? null : toVO(po);
    }

    @Override
    public Long createReport(OaTaskReportCreateDTO dto, Long userId, String userName) {
        CollabTaskReportPO po = new CollabTaskReportPO();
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
        reportMapper.insert(po);
        log.info("[OaTaskReportService] 创建汇报, taskId={}, id={}", dto.taskId(), po.getId());
        // 20261120-chenweihua 补操作日志：提交汇报
        taskLogService.record(dto.taskId(), "report", "提交汇报", null, po.getReportType(), userId, userName);
        return po.getId();
    }

    /**
     * 20261023-chenweihua：改用 LambdaUpdateWrapper 显式 set，
     * 因为 updateById 默认忽略 null，参与人清空「遇到的问题」等字段时会出现旧数据残留。
     */
    @Override
    public void updateReport(Long id, OaTaskReportCreateDTO dto, Long userId) {
        CollabTaskReportPO po = getOrNull(id);
        if (po == null) {
            throw new ServiceException("汇报不存在: id=" + id);
        }
        reportMapper.update(null, new LambdaUpdateWrapper<CollabTaskReportPO>()
                .eq(CollabTaskReportPO::getId, id)
                .set(CollabTaskReportPO::getContent, dto.content())
                .set(CollabTaskReportPO::getWorkItems, dto.workItems())
                .set(CollabTaskReportPO::getFinished, dto.finished())
                .set(CollabTaskReportPO::getFinishProgress, dto.finishProgress())
                .set(CollabTaskReportPO::getActualHours, dto.actualHours())
                .set(CollabTaskReportPO::getProblems, dto.problems())
                .set(CollabTaskReportPO::getSolutions, dto.solutions())
                .set(CollabTaskReportPO::getSupports, dto.supports())
                .set(CollabTaskReportPO::getNextPlan, dto.nextPlan())
                // 修改后回到未批阅状态，需重新批阅
                .set(CollabTaskReportPO::getReviewStatus, REVIEW_NONE)
                .set(CollabTaskReportPO::getReviewApproved, null)
                .set(CollabTaskReportPO::getReviewerId, null)
                .set(CollabTaskReportPO::getReviewerName, null)
                .set(CollabTaskReportPO::getReviewTime, null));
        // 20261120-chenweihua 补操作日志：编辑汇报
        taskLogService.record(po.getTaskId(), "report", "编辑汇报", null, dto.content(),
                userId, LoginHelper.getUsername());
    }

    @Override
    public void deleteReport(Long id, Long userId) {
        CollabTaskReportPO po = getOrNull(id);
        if (po == null) {
            return;
        }
        reportMapper.deleteById(id);
        // 20261120-chenweihua 补操作日志：删除汇报
        taskLogService.record(po.getTaskId(), "report", "删除汇报", po.getContent(), null,
                userId, LoginHelper.getUsername());
    }

    @Override
    public void likeReport(Long id) {
        // 点赞量未建模；留空实现，避免破坏既有接口契约
        log.info("[OaTaskReportService] 点赞汇报, id={}", id);
        // 20261120-chenweihua 补操作日志：点赞汇报（操作人取登录态）
        CollabTaskReportPO po = getOrNull(id);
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
        CollabTaskReportPO po = getOrNull(id);
        if (po == null) {
            throw new ServiceException("汇报不存在: id=" + id);
        }
        po.setReviewStatus(REVIEW_DONE);
        po.setReviewApproved(Boolean.TRUE.equals(dto.approved()) ? FINISHED_YES : FINISHED_NO);
        po.setReviewComment(dto.reviewComment());
        po.setReviewerId(reviewerId);
        po.setReviewerName(reviewerName);
        po.setReviewTime(LocalDateTime.now());
        reportMapper.updateById(po);
        // 20261120-chenweihua 补操作日志：审核汇报
        taskLogService.record(po.getTaskId(), "report", "审核汇报", null,
                Boolean.TRUE.equals(dto.approved()) ? "认可" : "不认可", reviewerId, reviewerName);
    }

    @Override
    public Long convertToChecklist(Long reportId, String content, Long subTaskId, Long userId) {
        if (!StringUtils.hasText(content)) {
            throw new ServiceException("整改要求不能为空");
        }
        CollabTaskReportPO po = getOrNull(reportId);
        if (po == null) {
            throw new ServiceException("汇报不存在: reportId=" + reportId);
        }
        // 复用检查事项服务：内部会校验 subTaskId 必须是该任务的直接子任务，
        // 并统一处理排序、默认周期与下次检查日，避免与 /checklist/add 行为分叉
        Long itemId = checkItemService.addCheckItem(new OaTaskCheckItemCreateDTO(
                po.getTaskId(), content, subTaskId, null, null, null, null), userId);
        // 记录整改动作（闭环留痕）
        CollabTaskReviewActionPO action = new CollabTaskReviewActionPO();
        action.setReportId(reportId);
        action.setTaskId(po.getTaskId());
        action.setActionType("checklist");
        action.setTargetId(itemId);
        action.setContent(content);
        action.setCreateBy(userId);
        reviewActionMapper.insert(action);
        // 20261120-chenweihua 补操作日志：汇报转任务（整改转检查项）
        taskLogService.record(po.getTaskId(), "report", "汇报转任务", null, content,
                userId, LoginHelper.getUsername());
        return itemId;
    }

    @Override
    public List<OaTaskTeamSummaryVO> teamSummary(String workDatePrefix, int limit) {
        LambdaQueryWrapper<CollabTaskReportPO> wrapper = new LambdaQueryWrapper<CollabTaskReportPO>()
                .like(StringUtils.hasText(workDatePrefix), CollabTaskReportPO::getWorkDate, workDatePrefix)
                .orderByDesc(CollabTaskReportPO::getCreateTime)
                .last(limit > 0 ? "LIMIT " + limit : "");
        List<CollabTaskReportPO> rows = reportMapper.selectList(wrapper);
        // 按 (汇报人, 归属周期) 分组
        Map<String, List<CollabTaskReportPO>> groups = rows.stream().collect(
                Collectors.groupingBy(r -> groupKey(r.getCreateBy(), r.getWorkDate()), LinkedHashMap::new,
                        Collectors.toList()));
        List<OaTaskTeamSummaryVO> result = new ArrayList<>();
        groups.forEach((key, list) -> {
            CollabTaskReportPO first = list.get(0);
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
        CollabTaskPO task = taskMapper.selectById(dto.taskId());
        if (task == null) {
            throw new ServiceException("任务不存在: id=" + dto.taskId());
        }
        if (!Objects.equals(task.getOwnerId(), userId)) {
            throw new ServiceException("只有任务负责人可以提交结项汇报");
        }

        List<CollabTaskReportPO> memberReports = reportMapper.selectList(
                new LambdaQueryWrapper<CollabTaskReportPO>()
                        .eq(CollabTaskReportPO::getTaskId, dto.taskId())
                        .eq(CollabTaskReportPO::getReportCategory, CATEGORY_MEMBER)
                        .orderByDesc(CollabTaskReportPO::getCreateTime));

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
                .map(CollabTaskReportPO::getId)
                .collect(Collectors.toList());
        if (!unreviewed.isEmpty()) {
            throw new ServiceException("还有 " + unreviewed.size() + " 条参与人汇报未评价，请逐条填写是否认可及理由后再结项");
        }

        LocalDateTime now = LocalDateTime.now();
        // 落评价（本次携带的才覆盖，历史已评价的保持原样）
        reviewMap.forEach((reportId, item) -> {
            CollabTaskReportPO target = memberReports.stream()
                    .filter(r -> r.getId().equals(reportId)).findFirst().orElse(null);
            if (target == null) {
                throw new ServiceException("评价的汇报不属于本任务: id=" + reportId);
            }
            reportMapper.update(null, new LambdaUpdateWrapper<CollabTaskReportPO>()
                    .eq(CollabTaskReportPO::getId, reportId)
                    .set(CollabTaskReportPO::getReviewStatus, REVIEW_DONE)
                    .set(CollabTaskReportPO::getReviewApproved,
                            Boolean.TRUE.equals(item.approved()) ? FINISHED_YES : FINISHED_NO)
                    .set(CollabTaskReportPO::getReviewComment, item.reviewComment())
                    .set(CollabTaskReportPO::getReviewerId, userId)
                    .set(CollabTaskReportPO::getReviewerName, userName)
                    .set(CollabTaskReportPO::getReviewTime, now));
        });

        // 落负责人结项汇报本体
        CollabTaskReportPO owner = new CollabTaskReportPO();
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
        reportMapper.insert(owner);

        Integer beforeStatus = task.getStatus();
        if (dto.finished() != null && dto.finished() == FINISHED_YES) {
            CollabTaskPO update = new CollabTaskPO();
            update.setId(task.getId());
            update.setStatus(OaTaskStatus.COMPLETED);
            update.setProgress(100);
            update.setCompleteTime(now);
            update.setActualEnd(now);
            update.setUpdateBy(userId);
            update.setUpdateTime(now);
            taskMapper.updateById(update);
            writeStatusLog(dto.taskId(), "负责人结项", OaTaskStatus.nameOf(beforeStatus),
                    OaTaskStatus.nameOf(OaTaskStatus.COMPLETED), userId, userName);
        } else if (dto.progress() != null) {
            CollabTaskPO update = new CollabTaskPO();
            update.setId(task.getId());
            update.setProgress(dto.progress());
            update.setUpdateBy(userId);
            update.setUpdateTime(now);
            taskMapper.updateById(update);
        }

        log.info("[OaTaskReportService] 结项汇报, taskId={}, finished={}, id={}",
                dto.taskId(), dto.finished(), owner.getId());
        return owner.getId();
    }

    @Override
    public List<OaTaskReportStatVO> getMemberReportStats(Long taskId) {
        CollabTaskPO task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在: id=" + taskId);
        }
        // 成员全集 = 负责人 + 参与人（去重、保持顺序），保证无人汇报时前端也能列出全员
        Set<Long> memberIds = new LinkedHashSet<>();
        if (task.getOwnerId() != null) {
            memberIds.add(task.getOwnerId());
        }
        memberIds.addAll(TaskConverter.toLongList(task.getParticipantIds()));

        List<CollabTaskReportPO> memberReports = reportMapper.selectList(
                new LambdaQueryWrapper<CollabTaskReportPO>()
                        .eq(CollabTaskReportPO::getTaskId, taskId)
                        .eq(CollabTaskReportPO::getReportCategory, CATEGORY_MEMBER)
                        .orderByDesc(CollabTaskReportPO::getCreateTime));

        Map<Long, List<CollabTaskReportPO>> byUser = memberReports.stream()
                .filter(r -> r.getCreateBy() != null)
                .collect(Collectors.groupingBy(CollabTaskReportPO::getCreateBy, LinkedHashMap::new,
                        Collectors.toList()));

        boolean overdueBase = isOverdue(task);
        List<OaTaskReportStatVO> result = new ArrayList<>(memberIds.size());
        for (Long uid : memberIds) {
            List<CollabTaskReportPO> list = byUser.getOrDefault(uid, List.of());
            CollabTaskReportPO latest = list.isEmpty() ? null : list.get(0);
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
            CollabTaskReportPO latest = list.get(0);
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
    private boolean isOverdue(CollabTaskPO task) {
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
        CollabTaskLogPO entity = new CollabTaskLogPO();
        entity.setTaskId(taskId);
        entity.setActionType("status");
        entity.setActionDesc(desc);
        entity.setBeforeValue(before);
        entity.setAfterValue(after);
        entity.setOperatorId(operatorId);
        entity.setOperatorName(operatorName);
        entity.setCreateTime(LocalDateTime.now());
        logMapper.insert(entity);
    }

    private String groupKey(Long createBy, String workDate) {
        return (createBy == null ? "0" : createBy) + "#" + (workDate == null ? "" : workDate);
    }

    private CollabTaskReportPO getOrNull(Long id) {
        return id == null ? null : reportMapper.selectById(id);
    }

    private static String formatDateTime(LocalDateTime time) {
        return time == null ? null : DT.format(time);
    }

    private static OaTaskReportVO toVO(CollabTaskReportPO po) {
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
