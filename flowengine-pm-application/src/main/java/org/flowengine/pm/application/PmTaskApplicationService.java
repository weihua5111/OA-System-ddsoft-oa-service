package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.common.core.domain.event.TaskSyncContext;
import org.flowengine.common.core.domain.event.TaskSyncEvent;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.application.support.PmRuleEngine;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.*;
import org.flowengine.pm.domain.repository.*;
import org.flowengine.pm.domain.service.LexoRank;
import org.flowengine.pm.domain.service.ProgressRollup;
import org.flowengine.pm.domain.service.ScheduleEngine;
import org.flowengine.pm.domain.service.WorkflowValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * WBS 任务应用服务（，B4 核心簇）
 * <p>
 * 树形 WBS + 四类依赖（环检测）+ 工作流跃迁（实际日期自动写入锁定）+ 四视图同源投影。
 * 摘要任务日期=子包络禁直编；基线字段仅冻结写入；安全角色任务无权者整体隐藏。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmTaskApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final int MAX_LEVEL_DEFAULT = 5;

    private final PmTaskRepository taskRepository;
    /** 任务同步到任务管理中心（collab_task 总表） */
    private final ApplicationEventPublisher eventPublisher;
    private final PmTaskUserRepository taskUserRepository;
    private final PmTaskDepRepository depRepository;
    private final PmProjectRepository projectRepository;
    private final PmMemberRepository memberRepository;
    private final PmMilestoneRepository milestoneRepository;
    private final PmBaselineRepository baselineRepository;
    private final PmBaselineItemRepository baselineItemRepository;
    private final PmIterationRepository iterationRepository;
    private final PmCalendarRepository calendarRepository;
    private final PmCommentRepository commentRepository;
    private final PmAttachmentRepository attachmentRepository;
    private final PmWorklogRepository worklogRepository;
    private final PmActivityRepository activityRepository;
    private final PmRecycleRepository recycleRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmNoticeSender noticeSender;
    private final PmRuleEngine ruleEngine;
    private final WorkflowValidator workflowValidator = new WorkflowValidator();
    private final ProgressRollup progressRollup = new ProgressRollup();

    // ===================== 查询 =====================

    public IPage<PmTask> page(Long projectId, Integer pageNum, Integer pageSize, String title, String status,
                              String statusCategory, Long assigneeId, String priority, Long iterationId,
                              String itemType, Long parentId, String keyword) {
        permission.requireView(projectId);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 1000);
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        w.like(StringUtils.isNotBlank(title), PmTask::getTitle, title);
        w.eq(StringUtils.isNotBlank(status), PmTask::getStatus, status);
        w.eq(StringUtils.isNotBlank(statusCategory), PmTask::getStatusCategory, statusCategory);
        w.eq(assigneeId != null, PmTask::getAssigneeId, assigneeId);
        w.eq(StringUtils.isNotBlank(priority), PmTask::getPriority, priority);
        w.eq(iterationId != null, PmTask::getIterationId, iterationId);
        w.eq(StringUtils.isNotBlank(itemType), PmTask::getItemType, itemType);
        w.eq(parentId != null, PmTask::getParentId, parentId);
        if (StringUtils.isNotBlank(keyword)) {
            w.and(k -> k.like(PmTask::getTitle, keyword).or().like(PmTask::getTaskCode, keyword));
        }
        applySecurityFilter(w, projectId);
        w.orderByAsc(PmTask::getRank);
        return taskRepository.selectPage(new Page<>(pn, ps), w);
    }

    /** 安全角色任务：仅该角色成员 + owner/admin 可见，无权者整体隐藏（含分页计数） */
    private void applySecurityFilter(LambdaQueryWrapper<PmTask> w, Long projectId) {
        if (permission.isSuperAdmin()) {
            return;
        }
        String role = permission.roleOf(projectId);
        if ("owner".equals(role) || "admin".equals(role)) {
            return;
        }
        if (role == null) {
            w.isNull(PmTask::getSecurityRole);
            return;
        }
        w.and(s -> s.isNull(PmTask::getSecurityRole).or().eq(PmTask::getSecurityRole, role));
    }

    public List<Map<String, Object>> tree(Long projectId, Long iterationId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        w.eq(iterationId != null, PmTask::getIterationId, iterationId);
        applySecurityFilter(w, projectId);
        w.orderByAsc(PmTask::getRank);
        List<PmTask> tasks = taskRepository.selectList(w);
        ProgressRollup.Rollup rollup = progressRollup.rollup(tasks);
        Map<Long, Map<String, Object>> nodes = new LinkedHashMap<>();
        for (PmTask t : tasks) {
            nodes.put(t.getId(), toMap(t, rollup));
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (PmTask t : tasks) {
            Map<String, Object> node = nodes.get(t.getId());
            if (t.getParentId() != null && nodes.containsKey(t.getParentId())) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> children = (List<Map<String, Object>>) nodes.get(t.getParentId()).get("children");
                children.add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    private Map<String, Object> toMap(PmTask t, ProgressRollup.Rollup rollup) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", String.valueOf(t.getId()));
        m.put("projectId", String.valueOf(t.getProjectId()));
        m.put("taskNo", t.getTaskNo());
        m.put("taskCode", t.getTaskCode());
        m.put("title", t.getTitle());
        m.put("itemType", t.getItemType());
        m.put("parentId", t.getParentId() == null ? null : String.valueOf(t.getParentId()));
        m.put("level", t.getLevel());
        m.put("rank", t.getRank());
        m.put("status", t.getStatus());
        m.put("statusCategory", t.getStatusCategory());
        m.put("priority", t.getPriority());
        m.put("assigneeId", t.getAssigneeId() == null ? null : String.valueOf(t.getAssigneeId()));
        m.put("assigneeName", t.getAssigneeName());
        m.put("plannedStart", t.getPlannedStart());
        m.put("plannedEnd", t.getPlannedEnd());
        m.put("baselineStart", t.getBaselineStart());
        m.put("baselineEnd", t.getBaselineEnd());
        m.put("actualStart", t.getActualStart());
        m.put("actualEnd", t.getActualEnd());
        m.put("estimatedHours", t.getEstimatedHours());
        m.put("remainingHours", t.getRemainingHours());
        m.put("consumedHours", t.getConsumedHours());
        m.put("storyPoints", t.getStoryPoints());
        m.put("durationDays", t.getDurationDays());
        m.put("progress", rollup != null ? rollup.progress().getOrDefault(t.getId(), t.getProgress()) : t.getProgress());
        m.put("isMilestone", t.getIsMilestone());
        m.put("iterationId", t.getIterationId() == null ? null : String.valueOf(t.getIterationId()));
        m.put("totalFloat", t.getTotalFloat());
        m.put("securityRole", t.getSecurityRole());
        m.put("tags", t.getTags());
        m.put("changeFreeze", t.getChangeFreeze());
        m.put("extraJson", t.getExtraJson());
        m.put("description", t.getDescription());
        m.put("version", t.getVersion());
        if (rollup != null) {
            if (rollup.envelopeStart().containsKey(t.getId())) {
                m.put("plannedStart", rollup.envelopeStart().get(t.getId()));
            }
            if (rollup.envelopeEnd().containsKey(t.getId())) {
                m.put("plannedEnd", rollup.envelopeEnd().get(t.getId()));
            }
        }
        m.put("children", new ArrayList<Map<String, Object>>());
        return m;
    }

    public Map<String, Object> get(Long id) {
        PmTask t = requireTask(id);
        permission.requireView(t.getProjectId());
        checkSecurityView(t);
        List<PmTask> projectTasks = taskRepository.selectByProjectId(t.getProjectId());
        Map<String, Object> m = toMap(t, progressRollup.rollup(projectTasks));
        LambdaQueryWrapper<PmTaskUser> uw = new LambdaQueryWrapper<>();
        uw.eq(PmTaskUser::getTaskId, id);
        List<PmTaskUser> users = taskUserRepository.selectList(uw);
        m.put("participants", users.stream().filter(u -> "participant".equals(u.getKind())).map(u -> Map.of("userId", String.valueOf(u.getUserId()), "userName", u.getUserName() == null ? "" : u.getUserName())).toList());
        m.put("watchers", users.stream().filter(u -> "watcher".equals(u.getKind())).map(u -> Map.of("userId", String.valueOf(u.getUserId()), "userName", u.getUserName() == null ? "" : u.getUserName())).toList());
        LambdaQueryWrapper<PmTaskDep> dw = new LambdaQueryWrapper<>();
        dw.eq(PmTaskDep::getPredId, id).or().eq(PmTaskDep::getSuccId, id);
        m.put("deps", depRepository.selectList(dw));
        LambdaQueryWrapper<PmTask> cw = new LambdaQueryWrapper<>();
        cw.eq(PmTask::getParentId, id);
        m.put("children", taskRepository.selectList(cw));
        return m;
    }

    private void checkSecurityView(PmTask t) {
        if (t.getSecurityRole() == null || permission.isSuperAdmin()) {
            return;
        }
        String role = permission.roleOf(t.getProjectId());
        if (!t.getSecurityRole().equals(role) && !"owner".equals(role) && !"admin".equals(role)) {
            throw new ServiceException("无权访问该任务", 403);
        }
    }

    private PmTask requireTask(Long id) {
        PmTask t = taskRepository.selectById(id);
        if (t == null) {
            throw new ServiceException("任务不存在或已被删除");
        }
        return t;
    }

    private void updateTaskOrConflict(PmTask patch, Integer version) {
        if (taskRepository.updateWithVersion(patch, version) == 0) {
            throw new ServiceException("任务已被其他人修改，请刷新后重试", 409);
        }
    }

    private void requireIterationInProject(Long iterationId, Long projectId) {
        PmIteration it = iterationRepository.selectById(iterationId);
        if (it == null || !projectId.equals(it.getProjectId())) {
            throw new ServiceException("迭代不存在或不属于该项目");
        }
    }

    // ===================== 写入 =====================

    @Transactional(rollbackFor = Exception.class)
    public Long create(PmTask entity, List<Long> participants, List<Long> watchers) {
        Long projectId = entity.getProjectId();
        permission.requireWritable(projectId);
        permission.require(projectId, "task:create");
        PmProject project = permission.requireProject(projectId);
        if (StringUtils.isBlank(entity.getTitle())) {
            throw new ServiceException("任务标题不能为空");
        }
        if (entity.getTitle().length() > 300) {
            throw new ServiceException("任务标题最多 300 字");
        }
        PmConfigModel config = PmConfigs.parse(project.getConfigJson());
        String itemType = entity.getItemType() == null ? "task" : entity.getItemType();
        if (config.getItemTypes() == null || config.getItemTypes().stream().noneMatch(i -> i.getKey().equals(itemType))) {
            throw new ServiceException("项目未配置工作项类型：" + itemType);
        }
        int level = 1;
        String path;
        if (entity.getParentId() != null) {
            PmTask parent = requireTask(entity.getParentId());
            if (!parent.getProjectId().equals(projectId)) {
                throw new ServiceException("父任务不属于本项目");
            }
            level = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
            int maxLevel = config.getItemTypes().stream().filter(i -> i.getKey().equals(itemType))
                    .map(PmConfigModel.ItemType::getMaxLevel).filter(Objects::nonNull).findFirst().orElse(MAX_LEVEL_DEFAULT);
            if (level > maxLevel) {
                throw new ServiceException("任务层级超过上限 " + maxLevel);
            }
            path = parent.getPath();
        } else {
            path = "/";
        }
        validateDates(entity.getPlannedStart(), entity.getPlannedEnd());

        // 编号：项目计数器自增（乐观锁兜底并发）
        PmProject patch = new PmProject();
        patch.setId(projectId);
        patch.setTaskSeq((project.getTaskSeq() == null ? 0 : project.getTaskSeq()) + 1);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(patch, project.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请重试", 409);
        }
        int taskNo = patch.getTaskSeq();
        entity.setTaskNo(taskNo);
        entity.setTaskCode(project.getProjectKey() + "-" + taskNo);
        entity.setItemType(itemType);
        entity.setLevel(level);
        entity.setPath(path);
        entity.setSortNo(taskNo);
        PmConfigModel.Status initial = workflowValidator.initialStatus(config, itemType);
        entity.setStatus(initial.getKey());
        entity.setStatusCategory(initial.getCategory());
        entity.setPriority(entity.getPriority() == null ? "P2" : entity.getPriority());
        entity.setRank(nextRank(projectId, entity.getParentId()));
        if (entity.getAssigneeId() != null) {
            entity.setAssigneeName(memberName(projectId, entity.getAssigneeId()));
        }
        entity.setCreatorId(LoginHelper.getUserId());
        entity.setCreatorName(LoginHelper.getNickName());
        if (entity.getEstimatedHours() == null) {
            entity.setEstimatedHours(BigDecimal.ZERO);
        }
        if (entity.getRemainingHours() == null) {
            entity.setRemainingHours(entity.getEstimatedHours());
        }
        entity.setConsumedHours(BigDecimal.ZERO);
        entity.setProgress(entity.getProgress() == null ? 0 : entity.getProgress());
        entity.setDurationDays(durationDays(entity.getPlannedStart(), entity.getPlannedEnd()));
        entity.setIsMilestone(entity.getIsMilestone() == null ? "0" : entity.getIsMilestone());
        entity.setConstraintType(entity.getConstraintType() == null ? "asap" : entity.getConstraintType());
        entity.setChangeFreeze("0");
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        taskRepository.insert(entity);
        // path 补自身 id
        PmTask pathPatch = new PmTask();
        pathPatch.setId(entity.getId());
        pathPatch.setPath(path + entity.getId() + "/");
        taskRepository.updateWithVersion(pathPatch, null);

        saveTaskUsers(entity.getId(), participants, watchers);
        publishSync(entity, "UPSERT");
        activityRecorder.record(projectId, "task", entity.getId(), "create", null);
        ruleEngine.fire(projectId, "create", "task", entity.getId(), null, null, null, false);
        if (entity.getAssigneeId() != null && !entity.getAssigneeId().equals(LoginHelper.getUserId())) {
            noticeSender.send(entity.getAssigneeId(), projectId, "task_assigned", "任务指派",
                    LoginHelper.getNickName() + " 将「" + entity.getTitle() + "」指派给你", "task", entity.getId());
        }
        return entity.getId();
    }

    /** 入参附带参与人/关注人（非表字段，前端传 userId 数组） */
    private void saveTaskUsers(Long taskId, List<Long> participants, List<Long> watchers) {
        if (participants != null) {
            for (Long uid : participants) {
                insertTaskUser(taskId, uid, "participant");
            }
        }
        if (watchers != null) {
            for (Long uid : watchers) {
                insertTaskUser(taskId, uid, "watcher");
            }
        }
    }

    private void insertTaskUser(Long taskId, Long uid, String kind) {
        LambdaQueryWrapper<PmTaskUser> w = new LambdaQueryWrapper<>();
        w.eq(PmTaskUser::getTaskId, taskId).eq(PmTaskUser::getUserId, uid).eq(PmTaskUser::getKind, kind);
        if (taskUserRepository.selectCount(w) > 0) {
            return;
        }
        PmTaskUser u = new PmTaskUser();
        u.setTaskId(taskId);
        u.setUserId(uid);
        u.setUserName(memberName(null, uid));
        u.setKind(kind);
        u.setTenantId(LoginHelper.getTenantId());
        u.setCreateBy(LoginHelper.getUserIdStr());
        u.setCreateTime(LocalDateTime.now());
        u.setDelFlag("0");
        taskUserRepository.insert(u);
    }

    private String memberName(Long projectId, Long userId) {
        if (projectId != null) {
            PmMember m = permission.memberOf(projectId);
            if (m != null && m.getUserId().equals(userId)) {
                return m.getUserName();
            }
            LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
            w.eq(PmMember::getProjectId, projectId).eq(PmMember::getUserId, userId);
            PmMember found = memberRepository.selectList(w).stream().findFirst().orElse(null);
            if (found != null) {
                return found.getUserName();
            }
        }
        return LoginHelper.getNickName();
    }

    private String nextRank(Long projectId, Long parentId) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        if (parentId == null) {
            w.isNull(PmTask::getParentId);
        } else {
            w.eq(PmTask::getParentId, parentId);
        }
        w.orderByDesc(PmTask::getRank).last("LIMIT 1");
        List<PmTask> last = taskRepository.selectList(w);
        return last.isEmpty() ? LexoRank.initial(0) : LexoRank.between(last.get(0).getRank(), null);
    }

    private void validateDates(LocalDate start, LocalDate end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("计划结束日期不能早于开始日期");
        }
    }

    private int durationDays(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            return 1;
        }
        return (int) Math.max(ChronoUnit.DAYS.between(start, end) + 1, 1);
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmTask entity) {
        PmTask existing = requireTask(entity.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "task:edit");
        checkSecurityView(existing);
        if ("closed".equals(existing.getStatusCategory())) {
            throw new ServiceException("已关闭任务禁编辑，请先 reopen");
        }
        boolean hasChildren = hasChildren(existing.getId());
        if (hasChildren && (entity.getPlannedStart() != null || entity.getPlannedEnd() != null)) {
            throw new ServiceException("摘要任务日期由子任务包络决定，不可直接编辑");
        }
        if ("1".equals(existing.getChangeFreeze()) && (entity.getPlannedStart() != null || entity.getPlannedEnd() != null)) {
            throw new ServiceException("任务处于变更冻结中，不可改期");
        }
        validateDates(entity.getPlannedStart() != null ? entity.getPlannedStart() : existing.getPlannedStart(),
                entity.getPlannedEnd() != null ? entity.getPlannedEnd() : existing.getPlannedEnd());
        PmTask patch = new PmTask();
        patch.setId(existing.getId());
        patch.setTitle(entity.getTitle());
        patch.setDescription(entity.getDescription());
        patch.setPriority(entity.getPriority());
        patch.setPlannedStart(entity.getPlannedStart());
        patch.setPlannedEnd(entity.getPlannedEnd());
        patch.setEstimatedHours(entity.getEstimatedHours());
        patch.setRemainingHours(entity.getRemainingHours());
        patch.setStoryPoints(entity.getStoryPoints());
        patch.setProgress(entity.getProgress());
        patch.setIterationId(entity.getIterationId());
        patch.setConstraintType(entity.getConstraintType());
        patch.setConstraintDate(entity.getConstraintDate());
        patch.setSecurityRole(entity.getSecurityRole());
        patch.setTags(entity.getTags());
        patch.setExtraJson(entity.getExtraJson());
        patch.setIsMilestone(entity.getIsMilestone());
        if (entity.getAssigneeId() != null) {
            patch.setAssigneeId(entity.getAssigneeId());
            patch.setAssigneeName(memberName(existing.getProjectId(), entity.getAssigneeId()));
        }
        if (entity.getPlannedStart() != null || entity.getPlannedEnd() != null) {
            patch.setDurationDays(durationDays(
                    entity.getPlannedStart() != null ? entity.getPlannedStart() : existing.getPlannedStart(),
                    entity.getPlannedEnd() != null ? entity.getPlannedEnd() : existing.getPlannedEnd()));
        }
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "title", existing.getTitle(), entity.getTitle());
        PmActivityRecorder.addIfChanged(diffs, "status", existing.getStatus(), entity.getStatus());
        PmActivityRecorder.addIfChanged(diffs, "assigneeName", existing.getAssigneeName(), patch.getAssigneeName());
        PmActivityRecorder.addIfChanged(diffs, "plannedStart", existing.getPlannedStart(), entity.getPlannedStart());
        PmActivityRecorder.addIfChanged(diffs, "plannedEnd", existing.getPlannedEnd(), entity.getPlannedEnd());
        PmActivityRecorder.addIfChanged(diffs, "priority", existing.getPriority(), entity.getPriority());
        PmActivityRecorder.addIfChanged(diffs, "progress", existing.getProgress(), entity.getProgress());
        int rows = taskRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "任务已被其他人修改，请刷新后重试" : "任务不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        // 同步必须用「旧值 + 本次改动」的快照：直接传 existing 会把旧标题/旧日期写回总表，
        // 双向同步下等于用工作台的修改去覆盖原系统后又立刻被旧值冲掉
        publishSync(mergeForSync(existing, entity), "UPSERT");
        activityRecorder.record(existing.getProjectId(), "task", existing.getId(), "update", diffs);
        for (Map<String, Object> d : diffs) {
            ruleEngine.fire(existing.getProjectId(), "field_change", "task", existing.getId(),
                    (String) d.get("field"), d.get("before"), d.get("after"), false);
        }
        if (entity.getAssigneeId() != null && !entity.getAssigneeId().equals(existing.getAssigneeId())
                && !entity.getAssigneeId().equals(LoginHelper.getUserId())) {
            noticeSender.send(entity.getAssigneeId(), existing.getProjectId(), "task_assigned", "任务指派",
                    LoginHelper.getNickName() + " 将「" + existing.getTitle() + "」指派给你", "task", existing.getId());
        }
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    private boolean hasChildren(Long taskId) {
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getParentId, taskId);
        return taskRepository.selectCount(w) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public void transition(Long id, String toStatus, String comment) {
        PmTask existing = requireTask(id);
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "task:transition");
        PmProject project = permission.requireProject(existing.getProjectId());
        PmConfigModel config = PmConfigs.parse(project.getConfigJson());
        Map<String, String> extra = parseExtra(existing.getExtraJson());
        String role = permission.roleOf(existing.getProjectId());
        PmConfigModel.Status target = workflowValidator.validateTransition(config, existing.getItemType(),
                existing.getStatus(), toStatus, role == null ? "guest" : role, extra);
        PmTask patch = new PmTask();
        patch.setId(id);
        patch.setStatus(target.getKey());
        patch.setStatusCategory(target.getCategory());
        LocalDateTime now = LocalDateTime.now();
        if ("doing".equals(target.getCategory()) && existing.getActualStart() == null) {
            patch.setActualStart(now);
        }
        if (("done".equals(target.getCategory()) || "closed".equals(target.getCategory())) && existing.getActualEnd() == null) {
            patch.setActualEnd(now);
            if ("done".equals(target.getCategory())) {
                patch.setProgress(100);
                patch.setRemainingHours(BigDecimal.ZERO);
            }
        }
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(now);
        int rows = taskRepository.updateWithVersion(patch, existing.getVersion());
        if (rows == 0) {
            throw new ServiceException("任务已被其他人修改，请刷新后重试", 409);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        diffs.add(PmActivityRecorder.diff("status", existing.getStatus(), target.getKey()));
        existing.setStatus(target.getKey());
        publishSync(existing, "UPSERT");
        activityRecorder.record(existing.getProjectId(), "task", id, "transition", diffs);
        ruleEngine.fire(existing.getProjectId(), "status_change", "task", id, "status", existing.getStatus(), target.getKey(), false);
        if (existing.getAssigneeId() != null && !existing.getAssigneeId().equals(LoginHelper.getUserId())) {
            noticeSender.send(existing.getAssigneeId(), existing.getProjectId(), "task_status", "任务状态变更",
                    "「" + existing.getTitle() + "」" + existing.getStatus() + " → " + target.getKey()
                            + (comment == null ? "" : "（" + comment + "）"), "task", id);
        }
    }

    /**
     * 把项目任务同步到任务管理中心总表。
     * 项目名作为 bizName，项目 ID 作为 bizId（监听器据此把 projectId 指回项目）。
     */
    private void publishSync(PmTask task, String action) {
        // 双向同步防循环：总表回写引起的变更不再往总表发正向事件
        if (TaskSyncContext.isBackSync()) {
            log.debug("[TaskSync] 总表回写触发的 PM 任务变更，跳过正向同步: id={}", task.getId());
            return;
        }
        try {
            String projectName = null;
            if (task.getProjectId() != null) {
                PmProject project = projectRepository.selectById(task.getProjectId());
                projectName = project == null ? null : project.getName();
            }
            eventPublisher.publishEvent(TaskSyncEvent.builder()
                    .action(action)
                    .source("PM")
                    .sourceId(task.getId())
                    .bizType("project")
                    .bizId(task.getProjectId())
                    .bizName(projectName)
                    .title(task.getTitle())
                    .description(task.getDescription())
                    .taskType(task.getItemType())
                    .sourceStatus(task.getStatus())
                    .priority(task.getPriority())
                    .ownerId(task.getAssigneeId())
                    .creatorId(task.getCreatorId())
                    .deptId(null)
                    .startTime(toDateTime(task.getPlannedStart()))
                    .deadline(toDateTime(task.getPlannedEnd()))
                    .finishTime(task.getActualEnd())
                    .build());
        } catch (Exception e) {
            log.warn("[TaskSync] 发布 PM 任务同步事件失败: id={}", task.getId(), e);
        }
    }

    /**
     * 项目任务全量补同步到任务中心总表（20261206-chenweihua）。
     *
     * <p>历史项目任务只在保存/流转时发过同步事件，升级前的老数据没有 collab_task 副本；
     * 详情入口统一到任务中心后，打开老任务前需先补齐。逐条复用 publishSync（监听器按
     * (source, source_id) 幂等 upsert），可重复调用，不会产生重复副本。
     *
     * @return 本次补发的任务条数
     */
    public int syncProjectTasks(Long projectId) {
        if (projectId == null) {
            return 0;
        }
        List<PmTask> tasks = taskRepository.selectByProjectId(projectId);
        if (tasks == null || tasks.isEmpty()) {
            return 0;
        }
        for (PmTask task : tasks) {
            publishSync(task, "UPSERT");
        }
        return tasks.size();
    }

    /** 旧实体 + 本次编辑字段，作为发往总表的同步快照 */
    private PmTask mergeForSync(PmTask existing, PmTask entity) {
        PmTask merged = new PmTask();
        BeanUtils.copyProperties(existing, merged);
        if (entity.getTitle() != null) merged.setTitle(entity.getTitle());
        if (entity.getDescription() != null) merged.setDescription(entity.getDescription());
        if (entity.getPriority() != null) merged.setPriority(entity.getPriority());
        if (entity.getPlannedStart() != null) merged.setPlannedStart(entity.getPlannedStart());
        if (entity.getPlannedEnd() != null) merged.setPlannedEnd(entity.getPlannedEnd());
        if (entity.getEstimatedHours() != null) merged.setEstimatedHours(entity.getEstimatedHours());
        if (entity.getRemainingHours() != null) merged.setRemainingHours(entity.getRemainingHours());
        if (entity.getStoryPoints() != null) merged.setStoryPoints(entity.getStoryPoints());
        if (entity.getProgress() != null) merged.setProgress(entity.getProgress());
        if (entity.getIterationId() != null) merged.setIterationId(entity.getIterationId());
        if (entity.getConstraintType() != null) merged.setConstraintType(entity.getConstraintType());
        if (entity.getConstraintDate() != null) merged.setConstraintDate(entity.getConstraintDate());
        if (entity.getSecurityRole() != null) merged.setSecurityRole(entity.getSecurityRole());
        if (entity.getTags() != null) merged.setTags(entity.getTags());
        if (entity.getExtraJson() != null) merged.setExtraJson(entity.getExtraJson());
        if (entity.getIsMilestone() != null) merged.setIsMilestone(entity.getIsMilestone());
        if (entity.getAssigneeId() != null) {
            merged.setAssigneeId(entity.getAssigneeId());
            merged.setAssigneeName(memberName(existing.getProjectId(), entity.getAssigneeId()));
        }
        return merged;
    }

    /* ---------------- 任务中心反向同步（20261130） ---------------- */

    /**
     * 任务中心工作台编辑同步副本后回写 PM 原任务。
     *
     * <p>只覆盖总表能维护的字段；不经过 {@link #update(PmTask)}，
     * 避免项目工作流/权限/版本校验把系统回写当成用户编辑拒绝掉。
     */
    @Transactional(rollbackFor = Exception.class)
    public void applyCenterUpdate(TaskSyncBackEvent event) {
        if (event == null || event.getSourceId() == null) {
            return;
        }
        PmTask existing = taskRepository.selectById(event.getSourceId());
        if (existing == null) {
            log.warn("[TaskSyncBack] PM 原任务不存在，忽略回写: sourceId={}", event.getSourceId());
            return;
        }
        PmTask patch = new PmTask();
        patch.setId(existing.getId());
        if (event.getTitle() != null) patch.setTitle(event.getTitle());
        if (event.getDescription() != null) patch.setDescription(event.getDescription());
        if (event.getPriority() != null) patch.setPriority(mapCenterPriority(event.getPriority()));
        if (event.getProgress() != null) patch.setProgress(event.getProgress());
        if (event.getOwnerId() != null) {
            patch.setAssigneeId(event.getOwnerId());
            patch.setAssigneeName(memberName(existing.getProjectId(), event.getOwnerId()));
        }
        LocalDate start = event.getStartTime() == null ? null : event.getStartTime().toLocalDate();
        LocalDate end = event.getDeadline() == null ? null : event.getDeadline().toLocalDate();
        if (start != null) patch.setPlannedStart(start);
        if (end != null) patch.setPlannedEnd(end);
        validateDates(start != null ? start : existing.getPlannedStart(),
                end != null ? end : existing.getPlannedEnd());
        if (event.getFinishTime() != null) patch.setActualEnd(event.getFinishTime());
        if (event.getStatus() != null) {
            String[] status = mapCenterStatus(event.getStatus());
            if (status != null) {
                patch.setStatus(status[0]);
                patch.setStatusCategory(status[1]);
            }
        }
        patch.setUpdateBy(event.getOperatorName() != null ? event.getOperatorName() : "task-center");
        patch.setUpdateTime(LocalDateTime.now());
        taskRepository.updateWithVersion(patch, null);
        log.info("[TaskSyncBack] 回写 PM 任务: sourceId={}, operator={}",
                event.getSourceId(), event.getOperatorId());
    }

    /** 任务中心删除同步副本后回写 PM：删除原任务（单条，总表子树已由工作台递归处理） */
    @Transactional(rollbackFor = Exception.class)
    public void applyCenterDelete(Long sourceId) {
        if (sourceId == null || taskRepository.selectById(sourceId) == null) {
            return;
        }
        taskRepository.deleteByIds(List.of(sourceId));
        log.info("[TaskSyncBack] 回写删除 PM 任务: sourceId={}", sourceId);
    }

    /** 总表 9 态 → PM status key + statusCategory */
    private String[] mapCenterStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1, 2, 7 -> new String[]{"todo", "todo"};
            case 3, 4, 5 -> new String[]{"doing", "doing"};
            case 6 -> new String[]{"done", "done"};
            case 8, 9 -> new String[]{"closed", "closed"};
            default -> null;
        };
    }

    /** 总表 1低/2中/3高/4紧急 → PM P0-P3 */
    private String mapCenterPriority(Integer priority) {
        if (priority == null) {
            return null;
        }
        return switch (priority) {
            case 1 -> "P3";
            case 3 -> "P1";
            case 4 -> "P0";
            default -> "P2";
        };
    }

    private LocalDateTime toDateTime(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    private Map<String, String> parseExtra(String json) {
        if (StringUtils.isBlank(json)) {
            return Map.of();
        }
        try {
            Map<String, Object> raw = MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {
            });
            Map<String, String> out = new HashMap<>();
            raw.forEach((k, v) -> out.put(k, v == null ? null : String.valueOf(v)));
            return out;
        } catch (Exception e) {
            return Map.of();
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的任务");
        }
        for (Long id : ids) {
            PmTask t = requireTask(id);
            permission.requireWritable(t.getProjectId());
            permission.require(t.getProjectId(), "task:delete");
            // 级联：子树 + 依赖 + 参与人，同批进回收站
            List<PmTask> all = taskRepository.selectByProjectId(t.getProjectId());
            List<Long> subtree = new ArrayList<>();
            collectSubtree(id, all, subtree);
            LambdaQueryWrapper<PmTaskDep> dw = new LambdaQueryWrapper<>();
            dw.eq(PmTaskDep::getProjectId, t.getProjectId());
            List<Long> depIds = depRepository.selectList(dw).stream()
                    .filter(d -> subtree.contains(d.getPredId()) || subtree.contains(d.getSuccId()))
                    .map(PmTaskDep::getId).toList();
            LambdaQueryWrapper<PmTaskUser> uw = new LambdaQueryWrapper<>();
            uw.in(PmTaskUser::getTaskId, subtree);
            List<Long> userIds = taskUserRepository.selectList(uw).stream().map(PmTaskUser::getId).toList();
            // 任务下的评论/附件/工时随任务同批进回收站，恢复任务时一并还原
            LambdaQueryWrapper<PmComment> cw = new LambdaQueryWrapper<>();
            cw.eq(PmComment::getProjectId, t.getProjectId())
              .eq(PmComment::getTargetType, "task")
              .in(PmComment::getTargetId, subtree);
            List<Long> commentIds = commentRepository.selectList(cw).stream().map(PmComment::getId).toList();
            LambdaQueryWrapper<PmAttachment> aw = new LambdaQueryWrapper<>();
            aw.eq(PmAttachment::getProjectId, t.getProjectId())
              .eq(PmAttachment::getTargetType, "task")
              .in(PmAttachment::getTargetId, subtree);
            List<Long> attachmentIds = attachmentRepository.selectList(aw).stream().map(PmAttachment::getId).toList();
            LambdaQueryWrapper<PmWorklog> ww = new LambdaQueryWrapper<>();
            ww.in(PmWorklog::getTaskId, subtree);
            List<Long> worklogIds = worklogRepository.selectList(ww).stream().map(PmWorklog::getId).toList();
            taskRepository.deleteByIds(subtree);
            // 同步删除整个子树在总表中的副本
            for (Long deletedId : subtree) {
                PmTask deleted = new PmTask();
                deleted.setId(deletedId);
                publishSync(deleted, "DELETE");
            }
            depRepository.deleteByIds(depIds);
            taskUserRepository.deleteByIds(userIds);
            commentRepository.deleteByIds(commentIds);
            attachmentRepository.deleteByIds(attachmentIds);
            worklogRepository.deleteByIds(worklogIds);
            PmRecycle r = new PmRecycle();
            r.setProjectId(t.getProjectId());
            r.setTargetType("task");
            r.setTargetId(id);
            r.setTargetName(t.getTitle());
            try {
                Map<String, List<Long>> cascade = new LinkedHashMap<>();
                cascade.put("pm_task", subtree);
                cascade.put("pm_task_dep", depIds);
                cascade.put("pm_task_user", userIds);
                cascade.put("pm_comment", commentIds);
                cascade.put("pm_attachment", attachmentIds);
                cascade.put("pm_worklog", worklogIds);
                r.setCascadeJson(MAPPER.writeValueAsString(cascade));
            } catch (Exception e) {
                log.error("[PmTask] 级联清单序列化失败", e);
            }
            r.setDeletedBy(LoginHelper.getUserId());
            r.setDeletedName(LoginHelper.getNickName());
            r.setDeletedAt(LocalDateTime.now());
            r.setTenantId(LoginHelper.getTenantId());
            r.setCreateTime(LocalDateTime.now());
            recycleRepository.insert(r);
            activityRecorder.record(t.getProjectId(), "task", id, "delete", null);
        }
    }

    private void collectSubtree(Long id, List<PmTask> all, List<Long> out) {
        out.add(id);
        for (PmTask t : all) {
            if (id.equals(t.getParentId())) {
                collectSubtree(t.getId(), all, out);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public List<Map<String, Object>> batch(List<Long> ids, String action, Map<String, Object> payload) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Long id : ids) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", String.valueOf(id));
            try {
                switch (action == null ? "" : action) {
                    case "status" -> transition(id, (String) payload.get("status"), null);
                    case "assignee" -> {
                        PmTask t = requireTask(id);
                        permission.requireWritable(t.getProjectId());
                        permission.require(t.getProjectId(), "task:assign");
                        PmTask patch = new PmTask();
                        patch.setId(id);
                        Long uid = Long.valueOf(String.valueOf(payload.get("assigneeId")));
                        patch.setAssigneeId(uid);
                        patch.setAssigneeName(memberName(t.getProjectId(), uid));
                        patch.setUpdateBy(LoginHelper.getUserIdStr());
                        patch.setUpdateTime(LocalDateTime.now());
                        updateTaskOrConflict(patch, t.getVersion());
                    }
                    case "iteration" -> {
                        PmTask t = requireTask(id);
                        permission.requireWritable(t.getProjectId());
                        permission.require(t.getProjectId(), "task:edit");
                        Object it = payload.get("iterationId");
                        Long iterationId = it == null ? null : Long.valueOf(String.valueOf(it));
                        if (iterationId != null) {
                            requireIterationInProject(iterationId, t.getProjectId());
                        }
                        PmTask patch = new PmTask();
                        patch.setId(id);
                        patch.setIterationId(iterationId);
                        patch.setUpdateBy(LoginHelper.getUserIdStr());
                        patch.setUpdateTime(LocalDateTime.now());
                        updateTaskOrConflict(patch, t.getVersion());
                    }
                    case "delete" -> delete(List.of(id));
                    default -> throw new ServiceException("未知批量操作：" + action);
                }
                r.put("ok", true);
            } catch (Exception e) {
                r.put("ok", false);
                r.put("error", e.getMessage());
            }
            results.add(r);
        }
        return results;
    }

    @Transactional(rollbackFor = Exception.class)
    public void move(Long id, Long newParentId, String beforeId, String afterId) {
        PmTask t = requireTask(id);
        permission.requireWritable(t.getProjectId());
        permission.require(t.getProjectId(), "task:edit");
        if (newParentId != null) {
            if (newParentId.equals(id)) {
                throw new ServiceException("不能将任务移动到自身下");
            }
            PmTask parent = requireTask(newParentId);
            if (parent.getPath() != null && parent.getPath().contains("/" + id + "/")) {
                throw new ServiceException("不能将任务移动到其子任务下");
            }
            PmTask patch = new PmTask();
            patch.setId(id);
            patch.setParentId(newParentId);
            patch.setLevel((parent.getLevel() == null ? 1 : parent.getLevel()) + 1);
            patch.setPath(parent.getPath() + id + "/");
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            taskRepository.updateWithVersion(patch, null);
            // 子树 path/level 重建
            List<PmTask> all = taskRepository.selectByProjectId(t.getProjectId());
            rebuildPaths(id, patch.getPath(), patch.getLevel(), all);
        }
        if (beforeId != null || afterId != null) {
            rank(id, beforeId, afterId);
        }
    }

    private void rebuildPaths(Long parentId, String parentPath, int parentLevel, List<PmTask> all) {
        for (PmTask t : all) {
            if (parentId.equals(t.getParentId())) {
                String path = parentPath + t.getId() + "/";
                int level = parentLevel + 1;
                PmTask patch = new PmTask();
                patch.setId(t.getId());
                patch.setPath(path);
                patch.setLevel(level);
                taskRepository.updateWithVersion(patch, null);
                rebuildPaths(t.getId(), path, level, all);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public String rank(Long id, String beforeId, String afterId) {
        PmTask t = requireTask(id);
        permission.requireWritable(t.getProjectId());
        permission.require(t.getProjectId(), "task:edit");
        String before = beforeId == null ? null : requireTask(parseIdLocal(beforeId)).getRank();
        String after = afterId == null ? null : requireTask(parseIdLocal(afterId)).getRank();
        String newRank = LexoRank.between(before, after);
        PmTask patch = new PmTask();
        patch.setId(id);
        patch.setRank(newRank);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        taskRepository.updateWithVersion(patch, null);
        return newRank;
    }

    private Long parseIdLocal(String s) {
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            throw new ServiceException("ID格式错误");
        }
    }

    // ===================== 依赖 =====================

    public List<PmTaskDep> deps(Long taskId) {
        PmTask t = requireTask(taskId);
        permission.requireView(t.getProjectId());
        LambdaQueryWrapper<PmTaskDep> w = new LambdaQueryWrapper<>();
        w.eq(PmTaskDep::getPredId, taskId).or().eq(PmTaskDep::getSuccId, taskId);
        return depRepository.selectList(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long addDep(Long projectId, Long predId, Long succId, String depType, Integer lagDays) {
        permission.requireWritable(projectId);
        permission.require(projectId, "task:edit");
        PmTask pred = requireTask(predId);
        PmTask succ = requireTask(succId);
        if (!pred.getProjectId().equals(projectId) || !succ.getProjectId().equals(projectId)) {
            throw new ServiceException("依赖双方必须属于同一项目");
        }
        String type = depType == null ? "FS" : depType;
        if (!List.of("FS", "SS", "FF", "SF").contains(type)) {
            throw new ServiceException("依赖类型只能是 FS/SS/FF/SF");
        }
        LambdaQueryWrapper<PmTaskDep> dw = new LambdaQueryWrapper<>();
        dw.eq(PmTaskDep::getPredId, predId).eq(PmTaskDep::getSuccId, succId);
        if (depRepository.selectCount(dw) > 0) {
            throw new ServiceException("依赖关系已存在");
        }
        // 环检测：把新边加入全量依赖跑拓扑
        List<PmTaskDep> all = depRepository.selectByProjectId(projectId);
        List<ScheduleEngine.Dep> edges = new ArrayList<>();
        for (PmTaskDep d : all) {
            edges.add(new ScheduleEngine.Dep(d.getPredId(), d.getSuccId(), d.getDepType(), d.getLagDays() == null ? 0 : d.getLagDays()));
        }
        edges.add(new ScheduleEngine.Dep(predId, succId, type, lagDays == null ? 0 : lagDays));
        List<PmTask> tasks = taskRepository.selectByProjectId(projectId);
        List<ScheduleEngine.SchedTask> st = tasks.stream().map(x -> new ScheduleEngine.SchedTask(x.getId(),
                x.getPlannedStart(), x.getDurationDays() == null ? 1 : x.getDurationDays(),
                x.getConstraintType(), x.getConstraintDate(), hasChildren(x.getId()))).toList();
        new ScheduleEngine(Set.of()).schedule(st, edges);

        PmTaskDep dep = new PmTaskDep();
        dep.setProjectId(projectId);
        dep.setPredId(predId);
        dep.setSuccId(succId);
        dep.setDepType(type);
        dep.setLagDays(lagDays == null ? 0 : lagDays);
        dep.setTenantId(LoginHelper.getTenantId());
        dep.setCreateBy(LoginHelper.getUserIdStr());
        dep.setCreateTime(LocalDateTime.now());
        dep.setDelFlag("0");
        depRepository.insert(dep);
        activityRecorder.record(projectId, "task", succId, "dep_add",
                List.of(PmActivityRecorder.diff("dep", null, pred.getTaskCode() + " " + type + " " + lagDays)));
        return dep.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteDeps(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的依赖");
        }
        for (PmTaskDep d : depRepository.selectByIds(ids)) {
            permission.require(d.getProjectId(), "task:edit");
        }
        depRepository.deleteByIds(ids);
    }

    // ===================== 视图投影 =====================

    public Map<String, Object> gantt(Long projectId, Long iterationId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        w.eq(iterationId != null, PmTask::getIterationId, iterationId);
        List<PmTask> tasks = taskRepository.selectList(w);
        List<PmTaskDep> deps = depRepository.selectByProjectId(projectId);
        ScheduleEngine engine = new ScheduleEngine(holidays());
        List<ScheduleEngine.SchedTask> st = tasks.stream().map(x -> new ScheduleEngine.SchedTask(x.getId(),
                x.getPlannedStart(), x.getDurationDays() == null ? 1 : x.getDurationDays(),
                x.getConstraintType(), x.getConstraintDate(), hasChildren(x.getId()))).toList();
        List<ScheduleEngine.Dep> edges = deps.stream().map(d -> new ScheduleEngine.Dep(d.getPredId(), d.getSuccId(),
                d.getDepType(), d.getLagDays() == null ? 0 : d.getLagDays())).toList();
        ScheduleEngine.Result result = engine.schedule(st, edges);
        // 最新基线
        LambdaQueryWrapper<PmBaseline> bw = new LambdaQueryWrapper<>();
        bw.eq(PmBaseline::getProjectId, projectId).orderByDesc(PmBaseline::getVersionNo).last("LIMIT 1");
        List<PmBaseline> baselines = baselineRepository.selectList(bw);
        List<PmBaselineItem> items = baselines.isEmpty() ? List.of()
                : baselineItemRepository.selectList(new LambdaQueryWrapper<PmBaselineItem>()
                .eq(PmBaselineItem::getBaselineId, baselines.get(0).getId()));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tasks", tasks.stream().map(t -> toMap(t, null)).toList());
        out.put("deps", deps);
        out.put("criticalPath", result.criticalPath().stream().map(String::valueOf).toList());
        out.put("totalFloat", result.totalFloat());
        out.put("projectForecast", result.projectForecast());
        out.put("baselineItems", items);
        out.put("milestones", milestoneRepository.selectByProjectId(projectId));
        return out;
    }

    public Map<String, Object> kanban(Long projectId, Long iterationId) {
        permission.requireView(projectId);
        PmProject project = permission.requireProject(projectId);
        PmConfigModel config = PmConfigs.parse(project.getConfigJson());
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        w.eq(iterationId != null, PmTask::getIterationId, iterationId);
        applySecurityFilter(w, projectId);
        w.orderByAsc(PmTask::getRank);
        List<PmTask> tasks = taskRepository.selectList(w);
        // 列按工作项类型 task 的状态集（看板默认任务流）；其他类型状态并入同名类别列
        PmConfigModel.Workflow wf = config.getWorkflow().get("task");
        List<Map<String, Object>> columns = new ArrayList<>();
        if (wf != null && wf.getStatuses() != null) {
            for (PmConfigModel.Status s : wf.getStatuses()) {
                Map<String, Object> col = new LinkedHashMap<>();
                col.put("status", s.getKey());
                col.put("name", s.getName());
                col.put("category", s.getCategory());
                col.put("wipLimit", config.getWip() == null ? null : config.getWip().get(s.getKey()));
                List<PmTask> cards = tasks.stream().filter(t -> s.getKey().equals(t.getStatus())).toList();
                col.put("count", cards.size());
                col.put("cards", cards.stream().map(t -> toMap(t, null)).toList());
                columns.add(col);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("columns", columns);
        return out;
    }

    public List<Map<String, Object>> calendar(Long projectId, String month) {
        permission.requireView(projectId);
        YearMonth ym = month == null ? YearMonth.now() : YearMonth.parse(month);
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.eq(PmTask::getProjectId, projectId);
        w.le(PmTask::getPlannedStart, to).ge(PmTask::getPlannedEnd, from);
        applySecurityFilter(w, projectId);
        return taskRepository.selectList(w).stream().map(t -> toMap(t, null)).toList();
    }

    /** 排期计算并写回浮动/预测完工 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> schedule(Long projectId) {
        permission.requireWritable(projectId);
        permission.require(projectId, "task:schedule");
        List<PmTask> tasks = taskRepository.selectByProjectId(projectId);
        List<PmTaskDep> deps = depRepository.selectByProjectId(projectId);
        ScheduleEngine engine = new ScheduleEngine(holidays());
        List<ScheduleEngine.SchedTask> st = tasks.stream().map(x -> new ScheduleEngine.SchedTask(x.getId(),
                x.getPlannedStart(), x.getDurationDays() == null ? 1 : x.getDurationDays(),
                x.getConstraintType(), x.getConstraintDate(), hasChildren(x.getId()))).toList();
        List<ScheduleEngine.Dep> edges = deps.stream().map(d -> new ScheduleEngine.Dep(d.getPredId(), d.getSuccId(),
                d.getDepType(), d.getLagDays() == null ? 0 : d.getLagDays())).toList();
        ScheduleEngine.Result result = engine.schedule(st, edges);
        for (PmTask t : tasks) {
            Integer f = result.totalFloat().get(t.getId());
            if (f != null && !f.equals(t.getTotalFloat())) {
                PmTask patch = new PmTask();
                patch.setId(t.getId());
                patch.setTotalFloat(f);
                taskRepository.updateWithVersion(patch, null);
            }
        }
        PmProject project = permission.requireProject(projectId);
        if (result.projectForecast() != null) {
            PmProject patch = new PmProject();
            patch.setId(projectId);
            patch.setForecastEnd(result.projectForecast());
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            projectRepository.updateWithVersion(patch, project.getVersion());
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("es", result.es());
        out.put("ef", result.ef());
        out.put("ls", result.ls());
        out.put("lf", result.lf());
        out.put("totalFloat", result.totalFloat());
        out.put("criticalPath", result.criticalPath().stream().map(String::valueOf).toList());
        out.put("projectForecast", result.projectForecast());
        return out;
    }

    private Set<LocalDate> holidays() {
        LambdaQueryWrapper<PmCalendar> w = new LambdaQueryWrapper<>();
        w.ne(PmCalendar::getDayType, "workday");
        Set<LocalDate> out = new HashSet<>();
        for (PmCalendar c : calendarRepository.selectList(w)) {
            out.add(c.getCalDate());
        }
        return out;
    }

    public IPage<PmActivity> activities(Long taskId, Integer pageNum, Integer pageSize) {
        PmTask t = requireTask(taskId);
        permission.requireView(t.getProjectId());
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 1000);
        LambdaQueryWrapper<PmActivity> w = new LambdaQueryWrapper<>();
        w.eq(PmActivity::getTargetType, "task").eq(PmActivity::getTargetId, taskId)
                .orderByDesc(PmActivity::getCreateTime);
        return activityRepository.selectPage(new Page<>(pn, ps), w);
    }
}