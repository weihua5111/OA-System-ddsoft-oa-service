package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.OaTaskAutomationService;
import org.flowengine.oaproject.task.application.service.OaTaskConfigService;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.*;
import org.flowengine.oaproject.task.domain.repository.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 协同任务服务实现（真实持久化，替代原脚手架空壳）
 *
 * <p>状态机流转校验统一走 {@link OaTaskStatus#canTransition}；
 * 所有写操作落 {@code collab_task_log} 审计留痕。
 *
 */
@Slf4j
@Service("oaProjectTaskServiceImpl")
public class OaTaskServiceImpl implements OaTaskService {

    private final CollabTaskStorePort taskPort;
    private final CollabTaskMemberStorePort memberPort;
    private final CollabTaskDependencyStorePort dependencyPort;
    private final CollabTaskFavoriteStorePort favoritePort;
    private final CollabTaskLogStorePort logPort;
    private final CollabTaskReadStorePort readPort;
    private final CollabTaskChecklistStorePort checklistPort;
    private final CollabTaskRelationStorePort relationPort;
    private final OaTaskPermService taskPermService;
    private final OaTaskNotifyService notifyService;
    private final OaTaskConfigService configService;
    private final OaTaskAutomationService automationService;
    private final OaTaskCalendarSync calendarSync;
    /** 任务中心反向同步：同步副本的编辑/删除回写 CRM / PM 原系统 */
    private final ApplicationEventPublisher eventPublisher;
    /** 成员添加时校验用户存在并取展示名（task.member.add 能力入口） */
    private final UserService userService;

    public OaTaskServiceImpl(CollabTaskStorePort taskPort,
                             CollabTaskMemberStorePort memberPort,
                             CollabTaskDependencyStorePort dependencyPort,
                             CollabTaskFavoriteStorePort favoritePort,
                             CollabTaskLogStorePort logPort,
                             CollabTaskReadStorePort readPort,
                             CollabTaskChecklistStorePort checklistPort,
                             CollabTaskRelationStorePort relationPort,
                             OaTaskPermService taskPermService,
                             OaTaskNotifyService notifyService,
                             OaTaskConfigService configService,
                             OaTaskAutomationService automationService,
                             OaTaskCalendarSync calendarSync,
                             ApplicationEventPublisher eventPublisher,
                             UserService userService) {
        this.taskPort = taskPort;
        this.memberPort = memberPort;
        this.dependencyPort = dependencyPort;
        this.favoritePort = favoritePort;
        this.logPort = logPort;
        this.readPort = readPort;
        this.checklistPort = checklistPort;
        this.relationPort = relationPort;
        this.taskPermService = taskPermService;
        this.notifyService = notifyService;
        this.configService = configService;
        this.automationService = automationService;
        this.calendarSync = calendarSync;
        this.eventPublisher = eventPublisher;
        this.userService = userService;
    }

    /**
     * 同步副本写操作回写原系统（20261130）。
     *
     * <p>只有 source=CRM/PM 且带 sourceId 的副本才回写；任务中心原生任务没有来源，直接跳过。
     * 回写失败只记日志，不影响工作台本身的保存结果。
     */
    private void publishBackSync(CollabTask po, String action, Long userId, String userName) {
        if (po == null || po.getSource() == null || po.getSourceId() == null) {
            return;
        }
        String source = po.getSource().toUpperCase(Locale.ROOT);
        if (!"CRM".equals(source) && !"PM".equals(source)) {
            return;
        }
        try {
            eventPublisher.publishEvent(TaskSyncBackEvent.builder()
                    .action(action)
                    .source(source)
                    .sourceId(po.getSourceId())
                    .title(po.getTitle())
                    .description(po.getDescription())
                    .taskType(po.getType())
                    .status(po.getStatus())
                    .priority(po.getPriority())
                    .ownerId(po.getOwnerId())
                    .progress(po.getProgress())
                    .startTime(po.getPlanStart())
                    .deadline(po.getPlanEnd() != null ? po.getPlanEnd() : po.getDueDate())
                    .finishTime(po.getCompleteTime())
                    .participantIds(po.getParticipantIds())
                    .bizType(po.getBizType())
                    .bizId(po.getBizId())
                    .bizName(po.getBizName())
                    .operatorId(userId)
                    .operatorName(userName)
                    .build());
        } catch (Exception e) {
            log.warn("[TaskSyncBack] 发布回写事件失败: taskId={}, source={}, sourceId={}",
                    po.getId(), source, po.getSourceId(), e);
        }
    }

    // ==================== 基础 CRUD ====================

    @Override
    public IPage<OaTaskVO> queryTaskPage(OaTaskQueryDTO query) {
        Page<CollabTask> page = new Page<>(query.pageNoValue(), query.pageSizeValue());
        QueryWrapper<CollabTask> qw = new QueryWrapper<>();
        if (hasText(query.keyword())) {
            qw.and(w -> w.like("title", query.keyword())
                    .or().like("description", query.keyword()));
        }
        qw.eq(query.status() != null, "status", query.status());
        qw.eq(query.priority() != null, "priority", query.priority());
        qw.eq(query.projectId() != null, "project_id", query.projectId());
        // 按关联业务取数（客户 / 项目 / 合同等模块的任务面板与任务中心同源）
        applyBizFilters(qw, query);
        qw.eq(query.ownerId() != null, "owner_id", query.ownerId());
        qw.eq(query.creatorId() != null, "creator_id", query.creatorId());
        // 截止日期范围：起/止分别用 ge/le，避免 eq 连到同一字段导致范围恒空
        qw.ge(query.dueStart() != null, "due_date", query.dueStart());
        qw.le(query.dueEnd() != null, "due_date", query.dueEnd());
        if (hasText(query.tag())) {
            qw.like("tags", query.tag());
        }
        // P1-10：补齐原被前端 toQuery 丢弃的筛选条件
        applyAdvancedFilters(qw, query);
        // 数据范围服务端强制（P0-05）：原主查询全量返回，
        // MEMBER=self 的矩阵只在前端展示用，抓包即可越权读全员任务
        applyDataScope(qw);
        applyOrdering(qw, query);
        Page<CollabTask> result = taskPort.selectPage(page, qw);
        Page<OaTaskVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        Long uid = currentUserId();
        boolean hideCost = !taskPermService.canViewField(uid, "cost");
        boolean hideProject = !taskPermService.canViewField(uid, "project");
        voPage.setRecords(result.getRecords().stream()
                .map(po -> TaskConverter.maskSensitive(TaskConverter.toVO(po), hideCost, hideProject))
                .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public OaTaskVO getTaskDetail(Long id) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertViewAccess(po);
        return maskedVO(po);
    }

    /**  控制器入口专用：查看详情并写查看日志；内部调用仍走单参方法不记查看日志 */
    @Override
    public OaTaskVO getTaskDetail(Long id, Long operatorId, String operatorName) {
        OaTaskVO vo = getTaskDetail(id);
        if (vo != null) {
            writeLog(id, "view", "查看任务", null, null, operatorId, operatorName);
        }
        return vo;
    }

    @Override
    public OaTaskVO getTaskByTaskNo(String taskNo) {
        CollabTask po = taskPort.selectOne(
                new QueryWrapper<CollabTask>().eq("task_no", taskNo));
        if (po == null) {
            throw new ServiceException("任务不存在: taskNo=" + taskNo);
        }
        assertViewAccess(po);
        return maskedVO(po);
    }

    /**
     * 直接子任务查询。走 (parent_id) 单条件 + 与主表一致的排序，
     * 分解面板需要「按 sortOrder 稳定展示」，故与 getTreeView 的 createTime 排序刻意不同。
     */
    @Override
    public List<OaTaskVO> getChildren(Long taskId) {
        if (taskId == null) {
            return List.of();
        }
        CollabTask parent = requireTask(taskId, "任务不存在: id=" + taskId);
        assertViewAccess(parent);
        Long uid = currentUserId();
        boolean hideCost = !taskPermService.canViewField(uid, "cost");
        boolean hideProject = !taskPermService.canViewField(uid, "project");
        return taskPort.selectList(new QueryWrapper<CollabTask>()
                        .eq("parent_id", taskId)
                        .orderByAsc("sort_order")
                        .orderByAsc("id"))
                .stream()
                .map(po -> TaskConverter.maskSensitive(TaskConverter.toVO(po), hideCost, hideProject))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTask(OaTaskCreateDTO dto, Long userId, String userName) {
        CollabTask po = taskPort.create();
        po.setTitle(dto.title());
        po.setDescription(dto.description());
        po.setType(dto.type());
        po.setCategory(dto.category());
        po.setPriority(dto.priority() == null ? 2 : dto.priority());
        int status = dto.status() == null ? OaTaskStatus.PENDING : dto.status();
        if (status == OaTaskStatus.COMPLETED || status == OaTaskStatus.CLOSED) {
            throw new ServiceException("[TASK_STATE_001] 创建任务不允许直接设置为已完成或已结束状态，请使用状态流转接口");
        }
        po.setStatus(status);
        // 20261206-chenweihua：从项目页新建任务只带关联业务（bizType=project、bizId=项目ID），
        // 这里补 project_id，保证项目页任务列表（按 project_id 取数）能直接看到这条任务
        Long projectId = dto.projectId();
        if (projectId == null && "project".equalsIgnoreCase(dto.bizType()) && dto.bizId() != null) {
            projectId = dto.bizId();
        }
        po.setProjectId(projectId);
        po.setModuleId(dto.moduleId());
        po.setDeptId(dto.deptId());
        // 保存任务与模块的关联，模块任务面板据此取数
        po.setBizType(dto.bizType());
        po.setBizId(dto.bizId());
        po.setBizName(dto.bizName());
        po.setPlanStart(dto.planStart());
        po.setPlanEnd(dto.planEnd());
        po.setDueDate(dto.dueDate());
        po.setEstHours(dto.estHours() == null ? 0 : dto.estHours());
        po.setStoryPoints(dto.storyPoints());
        po.setWeight(dto.weight() == null ? 1 : dto.weight());
        po.setAcceptanceCriteria(dto.acceptanceCriteria());
        po.setTags(TaskConverter.joinString(dto.tags()));
        po.setParticipantIds(TaskConverter.joinLong(dto.participantIds()));
        po.setCcIds(TaskConverter.joinLong(dto.ccIds()));
        // 新增多选关联列（CSV）
        po.setProjectIds(TaskConverter.joinLong(dto.projectIds()));
        po.setGoalIds(TaskConverter.joinLong(dto.goalIds()));
        po.setAssigneeType("single");
        po.setLevel(1);
        po.setReadFlag(0);
        po.setProgress(0);
        // P2-01 自定义字段（按定义校验必填/类型/选项）；P2-06 任务集
        po.setCustomFields(configService.validateCustomFields(projectId, dto.customFields()));
        po.setSetId(dto.setId());
        po.setCreatorId(userId);
        // 负责人支持手选，未指定时回退为创建人（保持旧默认行为）
        Long ownerId = dto.ownerId() == null ? userId : dto.ownerId();
        po.setOwnerId(ownerId);
        po.setCreateBy(userId);
        po.setUpdateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        po.setTaskNo(generateTaskNo());
        // 父子层级：继承父节点层级与根节点
        if (dto.parentId() != null) {
            CollabTask parent = taskPort.selectById(dto.parentId());
            if (parent == null) {
                throw new ServiceException("父任务不存在: id=" + dto.parentId());
            }
            int childLevel = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
            if (childLevel > 5) {
                throw new ServiceException("子任务最多支持5层嵌套");
            }
            po.setParentId(dto.parentId());
            po.setRootId(parent.getRootId() == null ? parent.getId() : parent.getRootId());
            po.setLevel(childLevel);
        }
        taskPort.insert(po);
        // 负责人成员：手选负责人非创建人时姓名服务端不可知（前端展示走 CSV 映射，成员表存 null 名可接受，
        // 与 addTeamWorker 同口径），仅创建人本人时写入其姓名。
        saveMember(po.getId(), ownerId, Objects.equals(ownerId, userId) ? userName : null, "owner");
        writeLog(po.getId(), "create", "创建任务", null, po.getTitle(), userId, userName);
        // P1-06：创建即生成应读名单（负责人/参与人/抄送人）
        ensureReadReceipts(po);
        // P1-02：指派给他人时自动通知负责人
        if (!Objects.equals(ownerId, userId)) {
            notifyUsers(po, List.of(ownerId), "assign", "新任务指派",
                    "「" + po.getTitle() + "」已指派给你，请及时查看并确认进度", 1, userId);
        }
        // P2-12：创建事件触发自动化规则
        automationService.onTaskEvent(po, "created", Map.of());
        // P2-15：任务截止写入负责人日程
        calendarSync.sync(po);
        return po.getId();
    }

    @Override
    public Long getTaskOwnerId(Long id) {
        return requireTask(id, "任务不存在: id=" + id).getOwnerId();
    }

    // ==================== AI 能力写入口（ADR-002：写操作一律经领域应用服务） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateTaskFromCapability(String tenantId, Long userId, String userName, Long id,
                                                        String title, String description, Integer status,
                                                        Integer priority, Integer progress, LocalDateTime dueDate) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OaTaskService.updateTaskFromCapability");
        if (id == null) {
            throw new ServiceException("任务ID不能为空");
        }
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        CollabTask po = requireTask(id, "任务不存在或仅负责人/创建人可更新：" + id);
        if (!isOwnerOrCreator(po, userId)) {
            throw new ServiceException("任务不存在或仅负责人/创建人可更新：" + id);
        }
        String cleanTitle = title == null || title.isBlank() ? null : title.trim();
        if (cleanTitle != null && cleanTitle.length() > 300) {
            throw new ServiceException("任务标题不能超过300字");
        }
        String cleanDesc = description == null || description.isBlank() ? null : description.trim();
        if (cleanDesc != null && cleanDesc.length() > 5000) {
            throw new ServiceException("任务描述不能超过5000字");
        }
        if (priority != null && (priority < 1 || priority > 4)) {
            throw new ServiceException("优先级必须在1-4之间");
        }
        if (progress != null && (progress < 0 || progress > 100)) {
            throw new ServiceException("进度必须在0-100之间");
        }
        if (status != null && (status < OaTaskStatus.DRAFT || status > OaTaskStatus.CLOSED)) {
            throw new ServiceException("status 必须是 1～9 的领域状态编码");
        }
        OaTaskUpdateDTO dto = new OaTaskUpdateDTO(id, cleanTitle, cleanDesc, null, null, priority,
                null, null, null, null, null, dueDate, progress, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null);
        updateTask(dto, userId, userName);
        // status 不走整行 update，必须经领域 9 态状态机（流转合法性、完成时间/进度副作用由领域处理）
        if (status != null && !Objects.equals(po.getStatus(), status)) {
            updateTaskStatus(id, status, null, userId, userName);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("taskId", String.valueOf(id));
        out.put("updated", true);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteTaskFromCapability(String tenantId, Long userId, String userName, Long id) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OaTaskService.deleteTaskFromCapability");
        if (id == null) {
            throw new ServiceException("任务ID不能为空");
        }
        deleteTask(id, userId, userName);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("taskId", String.valueOf(id));
        out.put("deleted", true);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTaskMemberFromCapability(String tenantId, Long userId, String userName,
                                                           Long taskId, Long memberUserId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "OaTaskService.addTaskMemberFromCapability");
        if (taskId == null || memberUserId == null) {
            throw new ServiceException("任务ID与用户ID不能为空");
        }
        CollabTask po = requireTask(taskId, "任务不存在或仅负责人/创建人可添加成员：" + taskId);
        if (!isOwnerOrCreator(po, userId)) {
            throw new ServiceException("任务不存在或仅负责人/创建人可添加成员：" + taskId);
        }
        String memberName = resolveMemberName(memberUserId);
        if (memberName == null) {
            throw new ServiceException("用户不存在或不属于当前租户：" + memberUserId);
        }
        boolean exists = memberPort.selectCount(new QueryWrapper<CollabTaskMember>()
                .eq("task_id", taskId)
                .eq("user_id", memberUserId)) > 0;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("taskId", String.valueOf(taskId));
        out.put("userId", String.valueOf(memberUserId));
        if (exists) {
            out.put("added", false);
            return out;
        }
        // 角色值按领域口径写 teamworker（ADR-002 行为变更已备案）
        saveMember(taskId, memberUserId, memberName, "teamworker");
        writeLog(taskId, "teamworker", "添加任务成员", null, String.valueOf(memberUserId), userId, userName);
        out.put("added", true);
        return out;
    }

    /** 能力归属口径：负责人、创建人或 create_by。 */
    private boolean isOwnerOrCreator(CollabTask po, Long userId) {
        return userId != null && (Objects.equals(po.getOwnerId(), userId)
                || Objects.equals(po.getCreatorId(), userId)
                || Objects.equals(po.getCreateBy(), userId));
    }

    /** 校验用户存在（租户隔离由用户表的多租户拦截器保证）并取展示名。 */
    private String resolveMemberName(Long memberUserId) {
        try {
            String nick = userService.selectNicknameById(memberUserId);
            if (nick == null || nick.isBlank()) {
                nick = userService.selectUserNameById(memberUserId);
            }
            return nick == null || nick.isBlank() ? null : nick;
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTask(OaTaskUpdateDTO dto, Long userId, String userName) {
        CollabTask po = requireTask(dto.id(), "任务不存在: id=" + dto.id());
        assertTaskCollaborator(po, userId);
        String before = describe(po);
        if (dto.title() != null) {
            po.setTitle(dto.title());
        }
        if (dto.description() != null) {
            po.setDescription(dto.description());
        }
        if (dto.type() != null) {
            po.setType(dto.type());
        }
        if (dto.category() != null) {
            po.setCategory(dto.category());
        }
        if (dto.priority() != null) {
            po.setPriority(dto.priority());
        }
        if (dto.parentId() != null && !Objects.equals(dto.parentId(), po.getParentId())) {
            // 移动父级必须防环 + 重算整棵子树层级（P0-11）：
            // 原实现直改 parentId，可造 A→B→A 环，且 level/rootId 全部失真
            CollabTask parent = requireTask(dto.parentId(), "父任务不存在: id=" + dto.parentId());
            assertNoCycle(po.getId(), dto.parentId());
            int newLevel = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
            if (newLevel + subtreeDepth(po.getId()) - 1 > 5) {
                throw new ServiceException("子任务最多支持5层嵌套");
            }
            po.setParentId(parent.getId());
            po.setRootId(parent.getRootId() == null ? parent.getId() : parent.getRootId());
            po.setLevel(newLevel);
            refreshSubtree(po.getId(), newLevel, po.getRootId());
        }
        if (dto.projectId() != null) {
            po.setProjectId(dto.projectId());
        }
        if (dto.moduleId() != null) {
            po.setModuleId(dto.moduleId());
        }
        // 关联业务一并改动（传空即可解绑，模块面板立即不再显示）
        if (dto.bizType() != null || dto.bizId() != null || dto.bizName() != null) {
            po.setBizType(dto.bizType());
            po.setBizId(dto.bizId());
            po.setBizName(dto.bizName());
        }
        if (dto.planStart() != null) {
            po.setPlanStart(dto.planStart());
        }
        if (dto.planEnd() != null) {
            po.setPlanEnd(dto.planEnd());
        }
        if (dto.dueDate() != null) {
            po.setDueDate(dto.dueDate());
        }
        if (dto.progress() != null) {
            po.setProgress(dto.progress());
        }
        if (dto.estHours() != null) {
            po.setEstHours(dto.estHours());
        }
        if (dto.storyPoints() != null) {
            po.setStoryPoints(dto.storyPoints());
        }
        if (dto.weight() != null) {
            po.setWeight(dto.weight());
        }
        if (dto.riskLevel() != null) {
            po.setRiskLevel(dto.riskLevel());
        }
        if (dto.acceptanceCriteria() != null) {
            po.setAcceptanceCriteria(dto.acceptanceCriteria());
        }
        if (dto.tags() != null) {
            po.setTags(TaskConverter.joinString(dto.tags()));
        }
        if (dto.participantIds() != null) {
            po.setParticipantIds(TaskConverter.joinLong(dto.participantIds()));
        }
        if (dto.ccIds() != null) {
            po.setCcIds(TaskConverter.joinLong(dto.ccIds()));
        }
        // 详情可输入项 + 负责人手选 + 多选关联；update_time 仍由服务端自动维护
        if (dto.ownerId() != null) {
            po.setOwnerId(dto.ownerId());
        }
        if (dto.actualStart() != null) {
            po.setActualStart(dto.actualStart());
        }
        if (dto.actualEnd() != null) {
            po.setActualEnd(dto.actualEnd());
        }
        if (dto.actualHours() != null) {
            po.setActualHours(dto.actualHours());
        }
        if (dto.goalIds() != null) {
            po.setGoalIds(TaskConverter.joinLong(dto.goalIds()));
        }
        if (dto.projectIds() != null) {
            po.setProjectIds(TaskConverter.joinLong(dto.projectIds()));
        }
        // P2-01 自定义字段（传了才校验更新）；P2-06 任务集
        if (dto.customFields() != null) {
            po.setCustomFields(configService.validateCustomFields(po.getProjectId(), dto.customFields()));
        }
        if (dto.setId() != null) {
            po.setSetId(dto.setId());
        }
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(po);
        publishBackSync(po, "UPSERT", userId, userName);
        writeLog(po.getId(), "update", "更新任务", before, describe(po), userId, userName);
        // P2-15：日期/负责人变化同步日程
        calendarSync.sync(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTask(Long id, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        LocalDateTime now = LocalDateTime.now();
        // 递归 CTE 的 mapper 跳过了租户拦截器自动改写（否则会注入不存在的 s.tenant_id），
        // 这里显式取当前租户透传给递归 SQL，保证租户隔离不丢。
        String tenantId = TenantIsolationGuard.requireTenantId();
        // 整棵子树递归软删（P0-09）：原只删直接子任务，
        // 5 层嵌套下孙任务成孤儿；成员/依赖按子树全量清理，避免悬空引用
        List<Long> subtreeIds = taskPort.selectSubtreeIds(id, tenantId);
        // MP 逻辑删除仅置 del_flag=1，不填充删除人/删除时间；此处显式一并写入，
        // 保证回收站视图 delete_time 排序与 deleteBy/deleteTime 展示正常（B-P1-03）
        updateSoftDelete(id, userId, now);
        publishBackSync(po, "DELETE", userId, userName);
        // 子树中可能还有其它模块的同步副本：工作台整棵软删时逐个回写，避免原系统留下孤儿任务
        for (Long childId : subtreeIds) {
            publishBackSync(taskPort.selectById(childId), "DELETE", userId, userName);
        }
        taskPort.softDeleteSubtree(id, userId, tenantId);
        List<Long> allIds = new ArrayList<>(subtreeIds);
        allIds.add(id);
        memberPort.delete(new QueryWrapper<CollabTaskMember>().in("task_id", allIds));
        dependencyPort.delete(new QueryWrapper<CollabTaskDependency>()
                .in("task_id", allIds)
                .or().in("target_task_id", allIds));
        writeLog(id, "delete", "删除任务", po.getTitle(), null, userId, userName);
    }

    /** 软删单个任务：置 del_flag=1 同时写入删除人/删除时间。 */
    private void updateSoftDelete(Long id, Long userId, LocalDateTime now) {
        CollabTask updateVal = taskPort.create();
        updateVal.setDeleteBy(userId);
        updateVal.setDeleteTime(now);
        taskPort.update(updateVal, new UpdateWrapper<CollabTask>()
                .eq("id", id)
                .set("del_flag", 1));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteTasks(List<Long> ids, Long userId, String userName) {
        for (Long id : ids) {
            deleteTask(id, userId, userName);
        }
    }

    // ==================== 状态机 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTaskStatus(Long id, Integer status, Long userId, String userName) {
        updateTaskStatus(id, status, null, userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTaskStatus(Long id, Integer status, String reason, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        // 状态类端点补归属校验（P0-06）：原仅 update/delete/finish/assign
        // 校验，持 task:task:edit 的任意登录用户可改他人任务状态/进度
        assertTaskCollaborator(po, userId);
        // 负责人可直接改任意状态（产品决策：跳跃限制只约束非负责人，
        // 负责人自管任务无需逐级流转）；非负责人仍按 P2-02 项目工作流/默认 9 态状态机校验
        if (!Objects.equals(po.getOwnerId(), userId)
                && !configService.canTransition(po.getProjectId(), po.getStatus(), status)) {
            throw new ServiceException("非法状态流转: " + OaTaskStatus.nameOf(po.getStatus())
                    + " → " + OaTaskStatus.nameOf(status));
        }
        // P1-05：FS 前置未完成禁止开始（硬约束；前置任务清单随报错给出，便于定位阻塞源）
        if (Objects.equals(status, OaTaskStatus.IN_PROGRESS)) {
            assertPredecessorsCompleted(po);
        }
        Integer before = po.getStatus();
        po.setStatus(status);
        if (Objects.equals(status, OaTaskStatus.COMPLETED)) {
            po.setCompleteTime(LocalDateTime.now());
            po.setActualEnd(LocalDateTime.now());
            po.setProgress(100);
        }
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(po);
        if (Objects.equals(before, OaTaskStatus.COMPLETED)) {
            // 重开：清除完成标记。updateById 默认忽略 null 字段，必须显式 set null
            taskPort.update(null, new UpdateWrapper<CollabTask>()
                    .eq("id", id)
                    .set("complete_time", null)
                    .set("actual_end", null));
            // 同步事件的载荷取自 po，必须同步清掉内存里的旧完成时间
            po.setCompleteTime(null);
            po.setActualEnd(null);
        }
        publishBackSync(po, "UPSERT", userId, userName);
        // 原因并入 action_desc：日志表没有独立的 reason 列，加列要动迁移脚本，而这里只需要留痕展示
        String desc = (reason == null || reason.isBlank())
                ? "状态变更"
                : "状态变更：" + truncate(reason.trim(), 460);
        writeLog(id, "status", desc, OaTaskStatus.nameOf(before), OaTaskStatus.nameOf(status), userId, userName);
        // P1-02：状态流转自动通知任务相关人（操作人除外）；完成时额外通知后继任务负责人解除阻塞
        notifyTaskRelated(po, "status", "任务状态变更",
                "「" + po.getTitle() + "」" + OaTaskStatus.nameOf(before) + " → " + OaTaskStatus.nameOf(status), 1, userId);
        if (Objects.equals(status, OaTaskStatus.COMPLETED)) {
            notifySuccessorOwners(po, userId);
        }
        // P2-12：状态变更事件触发自动化规则
        automationService.onTaskEvent(po, "status_change", Map.of("from", before, "to", status));
    }

    /**
     * action_desc 是 varchar(500)，用户手填的超长原因不截断会直接让
     * 日志插入报错，并把已生效的状态变更一起回滚——「改状态失败」远比「原因显示不全」严重。
     */
    private String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    @Override
    public void updateTaskProgress(Long id, Integer progress, Long userId, String userName) {
        if (progress == null || progress < 0 || progress > 100) {
            throw new ServiceException("进度必须在0-100之间");
        }
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        // 先取旧值再更新，保证日志 before/after 反映真实前后值（§13.8 diff）
        Integer before = po.getProgress();
        po.setProgress(progress);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(po);
        publishBackSync(po, "UPSERT", userId, userName);
        writeLog(id, "progress", "更新进度", before == null ? "" : String.valueOf(before), String.valueOf(progress), userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finishTask(Long id, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        // /finish 明确为「强制完成」语义（P0-08）：跳过提交验收顺序，
        // 但拒绝从终态（已取消/已结束）完成，且独立留痕；常规完成仍走 submit→accept 正路
        if (Objects.equals(po.getStatus(), OaTaskStatus.COMPLETED)) {
            throw new ServiceException("任务已完成，无需重复操作");
        }
        if (Objects.equals(po.getStatus(), OaTaskStatus.CANCELLED)
                || Objects.equals(po.getStatus(), OaTaskStatus.CLOSED)) {
            throw new ServiceException("已取消/已结束任务不能完成");
        }
        Integer before = po.getStatus();
        LocalDateTime now = LocalDateTime.now();
        po.setStatus(OaTaskStatus.COMPLETED);
        po.setCompleteTime(now);
        po.setActualEnd(now);
        po.setProgress(100);
        po.setUpdateBy(userId);
        po.setUpdateTime(now);
        taskPort.updateById(po);
        publishBackSync(po, "UPSERT", userId, userName);
        writeLog(id, "finish", "强制完成（跳过提交验收）",
                OaTaskStatus.nameOf(before), OaTaskStatus.nameOf(OaTaskStatus.COMPLETED), userId, userName);
        notifyTaskRelated(po, "finish", "任务已完成", "「" + po.getTitle() + "」已完成", 1, userId);
        notifySuccessorOwners(po, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unfinishTask(Long id, Long userId, String userName) {
        // 重开：COMPLETED→IN_PROGRESS 已在状态机放行（P0-08），归属校验由 updateTaskStatus 统一执行
        updateTaskStatus(id, OaTaskStatus.IN_PROGRESS, "任务重开", userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void pauseTask(Long id, Long userId, String userName) {
        updateTaskStatus(id, OaTaskStatus.PAUSED, userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resumeTask(Long id, Long userId, String userName) {
        updateTaskStatus(id, OaTaskStatus.IN_PROGRESS, userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitTask(Long id, Long userId, String userName) {
        updateTaskStatus(id, OaTaskStatus.SUBMITTED, userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitForAccept(Long id, Long userId, String userName) {
        updateTaskStatus(id, OaTaskStatus.ACCEPTING, userId, userName);
        // P1-02：提交验收后强提醒创建人/负责人组织验收
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        notifyUsers(po, List.of(po.getCreatorId(), po.getOwnerId()), "accept", "任务待验收",
                "「" + po.getTitle() + "」已提交验收，请及时处理", 2, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectTask(Long id, String reason, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        // 负责人豁免驳回前置状态（负责人可从任意状态提交验收，驳回同口径）；
        // 非负责人仍须待提交/待验收
        if (!Objects.equals(po.getOwnerId(), userId)
                && !Objects.equals(po.getStatus(), OaTaskStatus.SUBMITTED)
                && !Objects.equals(po.getStatus(), OaTaskStatus.ACCEPTING)) {
            throw new ServiceException("仅待提交/待验收任务可驳回");
        }
        Integer before = po.getStatus();
        po.setStatus(OaTaskStatus.IN_PROGRESS);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(po);
        publishBackSync(po, "UPSERT", userId, userName);
        writeLog(id, "reject", "验收驳回", OaTaskStatus.nameOf(before), reason, userId, userName);
        // P1-02：驳回强提醒负责人，附驳回原因
        notifyUsers(po, List.of(po.getOwnerId()), "reject", "验收被驳回",
                "「" + po.getTitle() + "」验收被驳回" + (reason == null || reason.isBlank() ? "" : "：" + truncate(reason.trim(), 200)),
                2, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchUpdateStatus(List<Long> ids, Integer status, Long userId, String userName) {
        for (Long id : ids) {
            updateTaskStatus(id, status, userId, userName);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignExecutor(Long id, Long executorId, String executorName, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        Long before = po.getOwnerId();
        po.setOwnerId(executorId);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(po);
        publishBackSync(po, "UPSERT", userId, userName);
        saveMember(id, executorId, executorName, "owner");
        writeLog(id, "assign", "指派负责人",
                before == null ? "未指派" : String.valueOf(before),
                executorId == null ? "未指派" : String.valueOf(executorId),
                userId, userName);
        // P1-02/06：转派自动通知新负责人并补应读名单
        if (executorId != null && !Objects.equals(executorId, userId)) {
            notifyUsers(po, List.of(executorId), "assign", "任务转派",
                    "「" + po.getTitle() + "」已转派给你，请及时查看", 1, userId);
        }
        ensureReadReceipts(po);
    }

    // ==================== 多视图 ====================

    @Override
    public List<OaTaskVO> getTaskListView(OaTaskQueryDTO query) {
        Long uid = currentUserId();
        boolean hideCost = !taskPermService.canViewField(uid, "cost");
        boolean hideProject = !taskPermService.canViewField(uid, "project");
        return loadAll(query).stream()
                .map(po -> TaskConverter.maskSensitive(TaskConverter.toVO(po), hideCost, hideProject))
                .collect(Collectors.toList());
    }

    @Override
    public List<KanbanColumnVO> getKanbanView(OaTaskQueryDTO query) {
        List<CollabTask> all = loadAll(query);
        Long uid = currentUserId();
        boolean hideCost = !taskPermService.canViewField(uid, "cost");
        boolean hideProject = !taskPermService.canViewField(uid, "project");
        int[] statuses = {OaTaskStatus.PENDING, OaTaskStatus.IN_PROGRESS, OaTaskStatus.ACCEPTING,
                OaTaskStatus.COMPLETED, OaTaskStatus.PAUSED, OaTaskStatus.CANCELLED};
        List<KanbanColumnVO> columns = new ArrayList<>();
        for (int s : statuses) {
            List<OaTaskVO> tasks = all.stream()
                    .filter(t -> Objects.equals(t.getStatus(), s))
                    .map(po -> TaskConverter.maskSensitive(TaskConverter.toVO(po), hideCost, hideProject))
                    .collect(Collectors.toList());
            columns.add(new KanbanColumnVO(String.valueOf(s), OaTaskStatus.nameOf(s), tasks));
        }
        return columns;
    }

    @Override
    public List<GanttTaskVO> getGanttView(OaTaskQueryDTO query) {
        List<CollabTask> all = loadAll(query);
        // 批量加载全部任务的依赖并按 taskId 分组，避免每条任务的 N+1 查询
        List<Long> ids = all.stream().map(CollabTask::getId).collect(Collectors.toList());
        Map<Long, List<CollabTaskDependency>> depsByTask = dependencyPort.selectList(
                        new QueryWrapper<CollabTaskDependency>()
                                .in(!ids.isEmpty(), "task_id", ids)
                                .orderByAsc("create_time"))
                .stream()
                .collect(Collectors.groupingBy(CollabTaskDependency::getTaskId));

        List<GanttTaskVO> result = new ArrayList<>();
        for (CollabTask po : all) {
            if (po.getPlanStart() == null && po.getPlanEnd() == null) {
                continue; // 无排期任务不进入甘特
            }
            // 兼容单边缺省：仅起/止其一非空时，用另一方兜底，避免 toLocalDate() 空指针
            LocalDateTime start = po.getPlanStart() != null ? po.getPlanStart() : po.getPlanEnd();
            LocalDateTime end = po.getPlanEnd() != null ? po.getPlanEnd() : po.getPlanStart();
            List<GanttTaskVO.Dependency> deps = depsByTask.getOrDefault(po.getId(), List.of())
                    .stream().map(d -> new GanttTaskVO.Dependency(d.getId(),
                            String.valueOf(d.getTargetTaskId()),
                            d.getDepType() == null ? "FS" : d.getDepType()))
                    .collect(Collectors.toList());
            String cls = riskClass(po);
            result.add(new GanttTaskVO(po.getId(), po.getTitle(),
                    start.toLocalDate(), end.toLocalDate(),
                    po.getProgress() == null ? 0 : po.getProgress(),
                    po.getStatus(), OaTaskStatus.nameOf(po.getStatus()), po.getPriority(),
                    null, cls, deps));
        }
        return result;
    }

    @Override
    public List<TaskTreeVO> getTreeView(OaTaskQueryDTO query) {
        List<CollabTask> all = loadAll(query);
        List<TaskTreeVO> roots = new ArrayList<>();
        for (CollabTask po : all) {
            if (po.getParentId() == null) {
                roots.add(buildTree(po, all));
            }
        }
        roots.sort(Comparator.comparing(TaskTreeVO::id));
        return roots;
    }

    private TaskTreeVO buildTree(CollabTask node, List<CollabTask> all) {
        List<TaskTreeVO> children = all.stream()
                .filter(c -> Objects.equals(c.getParentId(), node.getId()))
                .map(c -> buildTree(c, all))
                .collect(Collectors.toList());
        return new TaskTreeVO(node.getId(), node.getTitle(), node.getStatus(),
                OaTaskStatus.nameOf(node.getStatus()), node.getOwnerId(), node.getProgress(), children);
    }

    // ==================== 统计 ====================

    @Override
    public OaTaskStatisticsVO getTaskStatistics(Long userId, Long projectId) {
        QueryWrapper<CollabTask> qw = new QueryWrapper<>();
        qw.eq(projectId != null, "project_id", projectId);
        applyDataScope(qw);
        return statistics(qw);
    }

    @Override
    public OaTaskStatisticsVO getMyTaskStatistics(Long userId) {
        QueryWrapper<CollabTask> qw = new QueryWrapper<>();
        qw.and(w -> w.eq("owner_id", userId)
                .or().eq("creator_id", userId));
        return statistics(qw);
    }

    // ==================== 阅读 / 复制 / 移动 / 层级 ====================

    @Override
    public void markAsRead(Long id, Long userId) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        // P1-06：按人回执（权威）；任务级 read_flag 保留兼容旧展示，不再作为已读判据
        CollabTaskRead receipt = readPort.selectOne(new QueryWrapper<CollabTaskRead>()
                .eq("task_id", id)
                .eq("user_id", userId));
        if (receipt == null) {
            receipt = readPort.create();
            receipt.setTaskId(id);
            receipt.setUserId(userId);
            receipt.setReadFlag(1);
            receipt.setReadTime(LocalDateTime.now());
            receipt.setCreateTime(LocalDateTime.now());
            readPort.insert(receipt);
        } else if (!Objects.equals(receipt.getReadFlag(), 1)) {
            receipt.setReadFlag(1);
            receipt.setReadTime(LocalDateTime.now());
            readPort.updateById(receipt);
        }
        po.setReadFlag(1);
        taskPort.updateById(po);
        writeLog(id, "read", "标记已读", null, String.valueOf(userId), userId, "");
    }

    @Override
    public List<Object> getReadReceipts(Long taskId) {
        requireTask(taskId, "任务不存在: id=" + taskId);
        return readPort.selectList(new QueryWrapper<CollabTaskRead>()
                        .eq("task_id", taskId)
                        .orderByAsc("create_time"))
                .stream()
                .map(r -> (Object) new ReadReceiptItem(r.getUserId(), r.getReadFlag(), r.getReadTime()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long copyTask(Long id, Long userId, String userName) {
        return copyTask(id, true, userId, userName);
    }

    /**
     * 复制任务（P1-13：withChildren=true 时带整棵子树 + 检查项 + 参与人）。
     * 副本状态重置为待开始、进度 0、负责人/创建人为操作人；检查项的 subTaskId 映射到新子任务。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long copyTask(Long id, boolean withChildren, Long userId, String userName) {
        CollabTask src = requireTask(id, "任务不存在: id=" + id);
        // BFS 收集源子树（含根），逐层复制并记录 旧ID→新ID 映射
        Map<Long, Long> idMap = new HashMap<>();
        List<CollabTask> level = List.of(src);
        Long newRootId = null;
        while (!level.isEmpty()) {
            List<CollabTask> next = new ArrayList<>();
            for (CollabTask node : level) {
                CollabTask copy = taskPort.create();
                copy.setTitle(Objects.equals(node.getId(), id) ? node.getTitle() + "(副本)" : node.getTitle());
                copy.setDescription(node.getDescription());
                copy.setType(node.getType());
                copy.setCategory(node.getCategory());
                copy.setStatus(OaTaskStatus.PENDING);
                copy.setPriority(node.getPriority());
                copy.setProjectId(node.getProjectId());
                copy.setModuleId(node.getModuleId());
                copy.setPlanStart(node.getPlanStart());
                copy.setPlanEnd(node.getPlanEnd());
                copy.setDueDate(node.getDueDate());
                copy.setEstHours(node.getEstHours());
                copy.setWeight(node.getWeight());
                copy.setAcceptanceCriteria(node.getAcceptanceCriteria());
                copy.setTags(node.getTags());
                copy.setParticipantIds(node.getParticipantIds());
                copy.setCcIds(node.getCcIds());
                copy.setLevel(node.getLevel());
                copy.setProgress(0);
                copy.setCreatorId(userId);
                copy.setOwnerId(userId);
                copy.setCreateBy(userId);
                copy.setUpdateBy(userId);
                copy.setCreateTime(LocalDateTime.now());
                copy.setUpdateTime(LocalDateTime.now());
                copy.setTaskNo(generateTaskNo());
                if (node.getParentId() != null && idMap.containsKey(node.getParentId())) {
                    copy.setParentId(idMap.get(node.getParentId()));
                }
                taskPort.insert(copy);
                idMap.put(node.getId(), copy.getId());
                if (Objects.equals(node.getId(), id)) {
                    newRootId = copy.getId();
                }
                // 成员随 copy（负责人重置为操作人，其余参与成员保留）
                List<CollabTaskMember> members = memberPort.selectList(new QueryWrapper<CollabTaskMember>()
                        .eq("task_id", node.getId()));
                for (CollabTaskMember m : members) {
                    if ("owner".equals(m.getRoleType())) {
                        saveMember(copy.getId(), userId, userName, "owner");
                    } else {
                        saveMember(copy.getId(), m.getUserId(), m.getUserName(), m.getRoleType());
                    }
                }
                if (withChildren) {
                    next.addAll(taskPort.selectList(new QueryWrapper<CollabTask>()
                            .eq("parent_id", node.getId())));
                }
            }
            level = next;
        }
        // 检查项随 copy：taskId/subTaskId 都映射到新树
        List<Long> sourceIds = new ArrayList<>(idMap.keySet());
        List<CollabTaskChecklist> items = checklistPort.selectList(new QueryWrapper<CollabTaskChecklist>()
                .in("task_id", sourceIds));
        for (CollabTaskChecklist item : items) {
            CollabTaskChecklist ci = checklistPort.create();
            ci.setTaskId(idMap.get(item.getTaskId()));
            ci.setTitle(item.getTitle());
            ci.setChecked(0);
            ci.setSortOrder(item.getSortOrder());
            ci.setSubTaskId(item.getSubTaskId() == null ? null : idMap.get(item.getSubTaskId()));
            ci.setCheckCycle(item.getCheckCycle());
            ci.setDueDate(item.getDueDate());
            ci.setAssigneeId(item.getAssigneeId());
            ci.setCreateBy(userId);
            ci.setCreateTime(LocalDateTime.now());
            checklistPort.insert(ci);
        }
        // 副本根节点 rootId 指向自身（子树 rootId 在插入时未设，统一回填）
        if (newRootId != null) {
            taskPort.update(null, new UpdateWrapper<CollabTask>()
                    .in("id", idMap.values())
                    .set("root_id", newRootId));
        }
        writeLog(newRootId, "copy", withChildren ? "复制任务（含子树/检查项/成员）" : "复制任务",
                String.valueOf(id), String.valueOf(newRootId), userId, userName);
        return newRootId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveToProject(Long id, Long projectId, String projectName, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        Long before = po.getProjectId();
        po.setProjectId(projectId);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(po);
        writeLog(id, "move", "移动项目", String.valueOf(before), String.valueOf(projectId), userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void convertToChildTask(Long id, Long parentId, Long userId, String userName) {
        CollabTask child = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(child, userId);
        CollabTask parent = requireTask(parentId, "父任务不存在: id=" + parentId);
        assertNoCycle(id, parentId);
        int childLevel = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
        if (childLevel + subtreeDepth(id) - 1 > 5) {
            throw new ServiceException("子任务最多支持5层嵌套");
        }
        child.setParentId(parentId);
        child.setRootId(parent.getRootId() == null ? parent.getId() : parent.getRootId());
        child.setLevel(childLevel);
        child.setUpdateBy(userId);
        child.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(child);
        refreshSubtree(id, childLevel, child.getRootId());
        writeLog(id, "toChild", "转为子任务", String.valueOf(id), String.valueOf(parentId), userId, userName);
    }

    @Override
    public void upgradeToParentTask(Long id, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        po.setParentId(null);
        po.setRootId(null);
        po.setLevel(1);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskPort.updateById(po);
        // 脱离子树后，后代的根改为自身（：原实现后代 rootId 仍指向旧根）
        refreshSubtree(id, 1, id);
        writeLog(id, "toParent", "升级为父任务", null, null, userId, userName);
    }

    // ==================== 协作者 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addTeamWorker(Long id, String userIds, Long userId, String userName) {
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        for (Long uid : TaskConverter.toLongList(userIds)) {
            saveMember(id, uid, null, "teamworker");
        }
        writeLog(id, "teamworker", "添加协作者", null, userIds, userId, userName);
    }

    @Override
    public void deleteTeamWorker(Long id, Long workerId, String userName) {
        // 接口签名无操作人参数，取登录态做归属校验（与 addTeamWorker 同口径）
        CollabTask po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, currentUserId());
        memberPort.delete(new QueryWrapper<CollabTaskMember>()
                .eq("task_id", id)
                .eq("user_id", workerId));
        // 补操作日志：移除协作者（操作人ID取登录态）
        writeLog(id, "teamworker", "移除协作者", null, String.valueOf(workerId), currentUserId(), userName);
    }

    @Override
    public List<Object> getTeamWorkerList(Long taskId) {
        return memberPort.selectList(new QueryWrapper<CollabTaskMember>()
                        .eq("task_id", taskId)
                        .orderByAsc("create_time"))
                .stream().map(m -> new WorkerItem(m.getUserId(), m.getUserName(), m.getRoleType()))
                .collect(Collectors.toList());
    }

    // ==================== 前驱/后继依赖 ====================

    @Override
    public void addPredecessor(Long id, Long predecessorId, String userName) {
        addPredecessor(id, predecessorId, "FS", 0, userName);
    }

    /**
     * 添加前驱依赖（P1-05：类型 FS/SS/FF/SF + 滞后量 + 环检测）。
     * 语义：id 依赖 predecessorId（predecessor 是前置）。
     */
    @Override
    public void addPredecessor(Long id, Long predecessorId, String depType, Integer lagDays, String userName) {
        requireTask(id, "任务不存在: id=" + id);
        requireTask(predecessorId, "前驱任务不存在: id=" + predecessorId);
        if (Objects.equals(id, predecessorId)) {
            throw new ServiceException("不能依赖自身");
        }
        String type = depType == null || depType.isBlank() ? "FS" : depType.trim().toUpperCase();
        if (!Set.of("FS", "SS", "FF", "SF").contains(type)) {
            throw new ServiceException("依赖类型仅支持 FS/SS/FF/SF");
        }
        // 环检测：若 predecessorId 已（传递）依赖 id，则本次添加会成环
        assertDependencyAcyclic(id, predecessorId);
        if (dependencyPort.selectCount(new QueryWrapper<CollabTaskDependency>()
                .eq("task_id", id)
                .eq("target_task_id", predecessorId)) > 0) {
            return;
        }
        CollabTaskDependency dep = dependencyPort.create();
        dep.setTaskId(id);
        dep.setTargetTaskId(predecessorId);
        dep.setDepType(type);
        dep.setLagDays(lagDays == null || lagDays < 0 ? 0 : lagDays);
        dependencyPort.insert(dep);
        // 补操作日志：新增前置任务（操作人ID取登录态）
        writeLog(id, "predecessor", "新增前置任务", null, String.valueOf(predecessorId), currentUserId(), userName);
    }

    @Override
    public void deletePredecessor(Long id, Long predecessorId) {
        dependencyPort.delete(new QueryWrapper<CollabTaskDependency>()
                .eq("task_id", id)
                .eq("target_task_id", predecessorId));
        // 补操作日志：删除前置任务（操作人取登录态）
        writeLog(id, "predecessor", "删除前置任务", String.valueOf(predecessorId), null,
                currentUserId(), LoginHelper.getUsername());
    }

    @Override
    public List<Object> getPredecessorList(Long taskId) {
        return dependencyPort.selectList(new QueryWrapper<CollabTaskDependency>()
                        .eq("task_id", taskId)
                        .orderByAsc("create_time"))
                .stream().map(DependencyItem::new).collect(Collectors.toList());
    }

    @Override
    public void addSuccessor(Long id, Long successorId, String userName) {
        addPredecessor(successorId, id, "FS", 0, userName);
    }

    @Override
    public void deleteSuccessor(Long id, Long successorId) {
        deletePredecessor(successorId, id);
    }

    @Override
    public List<Object> getSuccessorList(Long taskId) {
        return dependencyPort.selectList(new QueryWrapper<CollabTaskDependency>()
                        .eq("target_task_id", taskId)
                        .orderByAsc("create_time"))
                .stream().map(d -> new DependencyItem(d.getId(), d.getTaskId(), d.getDepType()))
                .collect(Collectors.toList());
    }

    // ==================== 收藏 ====================

    @Override
    public List<OaTaskVO> getFavoriteTasks(Long userId) {
        List<Long> taskIds = favoritePort.selectList(new QueryWrapper<CollabTaskFavorite>()
                        .eq("user_id", userId))
                .stream().map(CollabTaskFavorite::getTaskId).collect(Collectors.toList());
        if (taskIds.isEmpty()) {
            return List.of();
        }
        boolean hideCost = !taskPermService.canViewField(userId, "cost");
        boolean hideProject = !taskPermService.canViewField(userId, "project");
        return taskPort.selectBatchIds(taskIds).stream()
                .map(po -> TaskConverter.maskSensitive(TaskConverter.toVO(po), hideCost, hideProject))
                .collect(Collectors.toList());
    }

    @Override
    public void addFavorite(Long id, Long userId) {
        requireTask(id, "任务不存在: id=" + id);
        if (favoritePort.selectCount(new QueryWrapper<CollabTaskFavorite>()
                .eq("task_id", id)
                .eq("user_id", userId)) == 0) {
            CollabTaskFavorite f = favoritePort.create();
            f.setTaskId(id);
            f.setUserId(userId);
            f.setCreateTime(LocalDateTime.now());
            favoritePort.insert(f);
            // 补操作日志：收藏任务（仅实际新增时留痕）
            writeLog(id, "favorite", "收藏任务", null, null, userId, LoginHelper.getUsername());
        }
    }

    @Override
    public void removeFavorite(Long id, Long userId) {
        favoritePort.delete(new QueryWrapper<CollabTaskFavorite>()
                .eq("task_id", id)
                .eq("user_id", userId));
        // 补操作日志：取消收藏
        writeLog(id, "favorite", "取消收藏", null, null, userId, LoginHelper.getUsername());
    }

    @Override
    public boolean isFavorite(Long id, Long userId) {
        return favoritePort.selectCount(new QueryWrapper<CollabTaskFavorite>()
                .eq("task_id", id)
                .eq("user_id", userId)) > 0;
    }

    // ==================== 内部工具 ====================

    /**
     * P1-02 事件通知：给指定用户发站内信（去重、排除操作人）。
     * 通知是旁路副作用：失败只记错误日志，不回滚主操作（任务写成功但通知失败时，
     * 用户仍能在通知中心看到历史，而主操作回滚会造成「改了又没改」的更坏体验）。
     */
    private void notifyUsers(CollabTask po, List<Long> userIds, String bizType,
                             String title, String content, int level, Long excludeUserId) {
        try {
            List<OaTaskNotifyCreateDTO> dtos = userIds.stream()
                    .filter(Objects::nonNull)
                    .distinct()
                    .filter(uid -> !Objects.equals(uid, excludeUserId))
                    .map(uid -> new OaTaskNotifyCreateDTO(uid, po.getId(), title, content,
                            "system", level, bizType, po.getId(), bizType + ":" + po.getId()))
                    .collect(Collectors.toList());
            notifyService.sendBatch(dtos);
        } catch (Exception e) {
            log.error("[collab-task] 事件通知发送失败 taskId={} bizType={}", po.getId(), bizType, e);
        }
    }

    /** 通知任务相关人：负责人 + 创建人 + 参与人（排除操作人） */
    private void notifyTaskRelated(CollabTask po, String bizType, String title, String content,
                                   int level, Long excludeUserId) {
        List<Long> related = new ArrayList<>();
        related.add(po.getOwnerId());
        related.add(po.getCreatorId());
        related.addAll(TaskConverter.toLongList(po.getParticipantIds()));
        notifyUsers(po, related, bizType, title, content, level, excludeUserId);
    }

    /** P1-05：前置任务完成 → 通知后继任务负责人可以启动 */
    private void notifySuccessorOwners(CollabTask completed, Long excludeUserId) {
        List<CollabTaskDependency> successors = dependencyPort.selectList(
                new QueryWrapper<CollabTaskDependency>()
                        .eq("target_task_id", completed.getId()));
        for (CollabTaskDependency dep : successors) {
            CollabTask succ = taskPort.selectById(dep.getTaskId());
            if (succ != null) {
                notifyUsers(succ, List.of(succ.getOwnerId()), "unblock", "前置任务已完成",
                        "「" + completed.getTitle() + "」已完成，你的任务「" + succ.getTitle() + "」可以启动了",
                        1, excludeUserId);
            }
        }
    }

    /** P1-06：为负责人/参与人/抄送人补应读名单（幂等，已存在不覆盖已读状态） */
    private void ensureReadReceipts(CollabTask po) {
        Set<Long> users = new HashSet<>();
        if (po.getOwnerId() != null) {
            users.add(po.getOwnerId());
        }
        users.addAll(TaskConverter.toLongList(po.getParticipantIds()));
        users.addAll(TaskConverter.toLongList(po.getCcIds()));
        for (Long uid : users) {
            if (readPort.selectCount(new QueryWrapper<CollabTaskRead>()
                    .eq("task_id", po.getId())
                    .eq("user_id", uid)) == 0) {
                CollabTaskRead r = readPort.create();
                r.setTaskId(po.getId());
                r.setUserId(uid);
                r.setReadFlag(0);
                r.setCreateTime(LocalDateTime.now());
                readPort.insert(r);
            }
        }
    }

    /** P1-05：FS 前置未完成时禁止开始（列出阻塞任务标题） */
    private void assertPredecessorsCompleted(CollabTask po) {
        List<CollabTaskDependency> deps = dependencyPort.selectList(
                new QueryWrapper<CollabTaskDependency>()
                        .eq("task_id", po.getId()));
        List<String> blockers = new ArrayList<>();
        for (CollabTaskDependency dep : deps) {
            String type = dep.getDepType() == null ? "FS" : dep.getDepType();
            if (!"FS".equals(type)) {
                continue;
            }
            CollabTask pre = taskPort.selectById(dep.getTargetTaskId());
            if (pre != null && !Objects.equals(pre.getStatus(), OaTaskStatus.COMPLETED)) {
                blockers.add(pre.getTitle());
            }
        }
        if (!blockers.isEmpty()) {
            throw new ServiceException("前置任务未完成，不能开始：" + String.join("、", blockers));
        }
    }

    /** P1-05：依赖环检测——从 newPredecessorId 沿其前置链上溯，若能到达 taskId 则成环 */
    private void assertDependencyAcyclic(Long taskId, Long newPredecessorId) {
        Set<Long> visited = new HashSet<>();
        List<Long> stack = new ArrayList<>();
        stack.add(newPredecessorId);
        while (!stack.isEmpty()) {
            Long cur = stack.remove(stack.size() - 1);
            if (Objects.equals(cur, taskId)) {
                throw new ServiceException("不能形成循环依赖");
            }
            if (!visited.add(cur)) {
                continue;
            }
            dependencyPort.selectList(new QueryWrapper<CollabTaskDependency>()
                            .eq("task_id", cur))
                    .forEach(d -> stack.add(d.getTargetTaskId()));
        }
    }

    private CollabTask requireTask(Long id, String msg) {
        CollabTask po = taskPort.selectById(id);
        if (po == null) {
            throw new ServiceException(msg);
        }
        return po;
    }

    /**
     * 任务写操作归属校验：SYSTEM/LEADER 放行；否则需为创建人、负责人、参与者或任务成员，
     * 防止仅持 task:task:edit 等全局权限点的任意登录用户跨任务改/删/完成/指派。
     */
    private void assertTaskCollaborator(CollabTask po, Long userId) {
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        if (isPrivileged(userId) || isCollaborator(po, userId)) {
            return;
        }
        throw new ServiceException("无权操作该任务：仅任务创建人、负责人或成员可操作");
    }

    /** 读操作可见性：写归属之外再放行抄送人（抄送只读不可写）；项目任务跟随项目任务本身的可见性 */
    private void assertViewAccess(CollabTask po) {
        Long uid = currentUserId();
        if (isPrivileged(uid) || isCollaborator(po, uid) || inIdCsv(po.getCcIds(), uid) || isPmTask(po)) {
            return;
        }
        throw new ServiceException("无权查看该任务：仅任务相关人或管理者可查看");
    }

    /**
     * 项目任务放行查看（20261206-chenweihua）。
     *
     * <p>项目任务与任务中心已共用 collab_task 同一行，项目任务页/看板/甘特/日历的详情入口
     * 统一到任务中心详情页；能打开这些入口的用户本身已具备项目任务查询权限（pm:task:query），
     * 任务中心不再按成员归属二次拦截。写操作仍走 assertWritableAccess 的成员校验，不会因此获得编辑权。
     */
    private boolean isPmTask(CollabTask po) {
        return "PM".equalsIgnoreCase(po.getSource());
    }

    private boolean isPrivileged(Long userId) {
        String role = taskPermService.roleOf(userId);
        return OaTaskPermService.ROLE_SYSTEM.equals(role) || OaTaskPermService.ROLE_LEADER.equals(role);
    }

    private boolean isCollaborator(CollabTask po, Long userId) {
        return Objects.equals(po.getCreatorId(), userId)
                || Objects.equals(po.getCreateBy(), userId)
                || Objects.equals(po.getOwnerId(), userId)
                || inIdCsv(po.getParticipantIds(), userId)
                || memberPort.selectCount(new QueryWrapper<CollabTaskMember>()
                        .eq("task_id", po.getId())
                        .eq("user_id", userId)) > 0;
    }

    private Long currentUserId() {
        try {
            Long uid = LoginHelper.getUserId();
            if (uid != null) {
                return uid;
            }
        } catch (Exception ignore) {
            // 会话异常按未登录处理
        }
        throw new ServiceException("未登录或登录已过期");
    }

    /**
     * 数据范围（P0-05 → M4 正式模型）：all 全量；其余范围 = 本人相关 OR 允许部门。
     * 部门集合来自角色 data_scope（本部门/本部门及以下/自定义），由权限服务解析。
     * CSV 列用逗号包夹匹配，避免 userId=1 命中 11/21 的子串误判；成员表走参数化 EXISTS。
     */
    private void applyDataScope(QueryWrapper<CollabTask> qw) {
        Long uid = currentUserId();
        String kind = taskPermService.scopeOf(uid).dataScope();
        if ("all".equals(kind)) {
            return;
        }
        List<Long> deptIds = taskPermService.scopeDeptIds(uid);
        String pad = "%," + uid + ",%";
        qw.and(w -> {
            w.eq("owner_id", uid)
                    .or().eq("creator_id", uid)
                    .or().apply("(',' || COALESCE(participant_ids, '') || ',') LIKE {0}", pad)
                    .or().apply("(',' || COALESCE(cc_ids, '') || ',') LIKE {0}", pad)
                    .or().apply("EXISTS (SELECT 1 FROM collab_task_member m WHERE m.task_id = collab_task.id AND m.user_id = {0})", uid);
            if (!deptIds.isEmpty()) {
                w.or().in("dept_id", deptIds);
            }
        });
    }

    /** 单条 VO 脱敏入口（详情/按编号查询用） */
    private OaTaskVO maskedVO(CollabTask po) {
        Long uid = currentUserId();
        return TaskConverter.maskSensitive(TaskConverter.toVO(po),
                !taskPermService.canViewField(uid, "cost"),
                !taskPermService.canViewField(uid, "project"));
    }

    /** 防环：新父级不得是任务自身或其后代（沿祖先链上溯，层级上限 5，guard 兜底脏数据） */
    private void assertNoCycle(Long taskId, Long newParentId) {
        if (Objects.equals(taskId, newParentId)) {
            throw new ServiceException("不能将任务移动到自身之下");
        }
        Long cursor = newParentId;
        int guard = 0;
        while (cursor != null && guard++ < 64) {
            if (Objects.equals(cursor, taskId)) {
                throw new ServiceException("不能形成父子循环：目标父任务是当前任务的后代");
            }
            CollabTask p = taskPort.selectById(cursor);
            cursor = p == null ? null : p.getParentId();
        }
    }

    /** 子树深度（含根，BFS 逐层；超过 5 提前返回供上层拒绝） */
    private int subtreeDepth(Long rootId) {
        int depth = 1;
        List<Long> level = List.of(rootId);
        while (depth <= 5) {
            List<Long> next = taskPort.selectList(new QueryWrapper<CollabTask>()
                            .in("parent_id", level))
                    .stream().map(CollabTask::getId).collect(Collectors.toList());
            if (next.isEmpty()) {
                return depth;
            }
            depth++;
            level = next;
        }
        return depth;
    }

    /** 重算整棵子树的 level/rootId（每层一条批量 update，同层深度一致） */
    private void refreshSubtree(Long rootId, int rootLevel, Long rootIdValue) {
        List<Long> parents = List.of(rootId);
        int level = rootLevel;
        while (level < 5) {
            List<CollabTask> children = taskPort.selectList(new QueryWrapper<CollabTask>()
                    .in("parent_id", parents));
            if (children.isEmpty()) {
                return;
            }
            level++;
            final int childLevel = level;
            taskPort.update(null, new UpdateWrapper<CollabTask>()
                    .in("parent_id", parents)
                    .set("level", childLevel)
                    .set("root_id", rootIdValue));
            parents = children.stream().map(CollabTask::getId).collect(Collectors.toList());
        }
    }

    private boolean inIdCsv(String csv, Long userId) {
        if (csv == null || csv.isBlank() || userId == null) {
            return false;
        }
        for (String s : csv.split(",")) {
            if (String.valueOf(userId).equals(s.trim())) {
                return true;
            }
        }
        return false;
    }

    private List<CollabTask> loadAll(OaTaskQueryDTO query) {
        QueryWrapper<CollabTask> qw = new QueryWrapper<>();
        qw.eq(query != null && query.status() != null, "status", query == null ? null : query.status());
        qw.eq(query != null && query.projectId() != null, "project_id", query == null ? null : query.projectId());
        applyBizFilters(qw, query);
        qw.eq(query != null && query.ownerId() != null, "owner_id", query == null ? null : query.ownerId());
        applyAdvancedFilters(qw, query);
        applyDataScope(qw);
        qw.orderByAsc("sort_order").orderByAsc("id");
        return taskPort.selectList(qw);
    }

    /**
     * 任务与模块的关系过滤。
     *
     * <p>总表 collab_task 是所有任务的唯一展示入口：CRM / PM / 任务中心新建的任务都落在这里，
     * 每条任务带 source + biz_type + biz_id。模块（客户 / 项目 / 合同 / ...）的任务面板
     * 只需传自己的 biz_type + biz_id，即可看到「凡关联到本模块的任务」，与任务来自哪个模块无关。
     *
     * <p>历史任务中心原生任务只填了 project_id、没有 biz_*，项目面板额外用 project_id 兜底，
     * 避免老数据突然从项目任务面板消失。
     */
    private void applyBizFilters(QueryWrapper<CollabTask> qw, OaTaskQueryDTO q) {
        if (q == null) {
            return;
        }
        qw.eq(hasText(q.source()), "source", q.source());
        if (!hasText(q.bizType()) && q.bizId() == null) {
            return;
        }
        qw.and(w -> {
            w.eq(hasText(q.bizType()), "biz_type", q.bizType())
                    .eq(q.bizId() != null, "biz_id", q.bizId());
            if ("project".equalsIgnoreCase(q.bizType()) && q.bizId() != null) {
                w.or().eq("project_id", q.bizId());
            }
        });
    }

    /** P1-10 高级筛选：仅逾期/仅阻塞/风险/类型/父任务（阻塞=风险级≥3，与甘特 bar-blocked 同口径） */
    private void applyAdvancedFilters(QueryWrapper<CollabTask> qw, OaTaskQueryDTO q) {
        if (q == null) {
            return;
        }
        if (Boolean.TRUE.equals(q.overdueOnly())) {
            qw.lt("due_date", LocalDateTime.now())
                    .notIn("status", OaTaskStatus.COMPLETED, OaTaskStatus.CANCELLED, OaTaskStatus.CLOSED);
        }
        if (Boolean.TRUE.equals(q.blockedOnly())) {
            qw.ge("risk_level", 3);
        }
        if (Boolean.TRUE.equals(q.riskOnly())) {
            qw.ge("risk_level", 2);
        }
        if (hasText(q.type())) {
            qw.eq("type", q.type());
        }
        qw.eq(q.parentId() != null, "parent_id", q.parentId());
    }

    /** 排序字段白名单（防注入）：未指定/非法字段回退创建时间倒序 */
    private static final Map<String, String> ORDER_FIELDS =
            Map.of(
                    "createTime", "create_time",
                    "dueDate", "due_date",
                    "planEnd", "plan_end",
                    "priority", "priority",
                    "progress", "progress",
                    "status", "status"
            );

    private void applyOrdering(QueryWrapper<CollabTask> qw, OaTaskQueryDTO query) {
        // ORDER_FIELDS 是 Map.of 不可变 Map，get(null) 会直接抛
        // NullPointerException（JDK ImmutableCollections.probe 的 pk 空指针）。前端不传
        // orderBy 时 query.orderBy() 为 null，必须先判空再查白名单，null 回退默认排序。
        String orderBy = query == null ? null : query.orderBy();
        String col = orderBy == null ? null : ORDER_FIELDS.get(orderBy);
        if (col == null) {
            qw.orderByDesc("create_time");
            return;
        }
        qw.orderBy(true, "asc".equalsIgnoreCase(query.orderDir()), col);
    }

    private OaTaskStatisticsVO statistics(QueryWrapper<CollabTask> base) {
        // 单次查询按范围(taskId/projectId/ownerId)加载任务，内存聚合统计；
        // 避免原先 4 次 selectCount + 1 次 selectList 的 5 次 DB 往返
        //（逻辑删除已由 MP 自动追加 del_flag=0，overdue 依赖完整集合在内存判定）
        List<CollabTask> all = taskPort.selectList(base.clone());
        long total = all.size();
        long finished = all.stream()
                .filter(t -> Objects.equals(t.getStatus(), OaTaskStatus.COMPLETED)).count();
        long inProgress = all.stream()
                .filter(t -> Objects.equals(t.getStatus(), OaTaskStatus.IN_PROGRESS)).count();
        long cancelled = all.stream()
                .filter(t -> Objects.equals(t.getStatus(), OaTaskStatus.CANCELLED)).count();
        long overdue = all.stream().filter(this::isOverdue).count();
        return new OaTaskStatisticsVO(total, finished, total - finished, inProgress, overdue, cancelled);
    }

    private boolean isOverdue(CollabTask po) {
        return po.getDueDate() != null && po.getDueDate().isBefore(LocalDateTime.now())
                && !Objects.equals(po.getStatus(), OaTaskStatus.COMPLETED)
                && !Objects.equals(po.getStatus(), OaTaskStatus.CANCELLED)
                && !Objects.equals(po.getStatus(), OaTaskStatus.CLOSED);
    }

    private String riskClass(CollabTask po) {
        boolean overdue = isOverdue(po);
        if (overdue) {
            return "bar-overdue";
        }
        if (po.getRiskLevel() != null && po.getRiskLevel() >= 3) {
            return "bar-blocked";
        }
        return "bar-normal";
    }

    private void saveMember(Long taskId, Long userId, String userName, String roleType) {
        if (userId == null) {
            return;
        }
        if (memberPort.selectCount(new QueryWrapper<CollabTaskMember>()
                .eq("task_id", taskId)
                .eq("user_id", userId)) > 0) {
            return;
        }
        CollabTaskMember m = memberPort.create();
        m.setTaskId(taskId);
        m.setUserId(userId);
        m.setUserName(userName);
        m.setRoleType(roleType);
        m.setCreateTime(LocalDateTime.now());
        memberPort.insert(m);
    }

    private void writeLog(Long taskId, String actionType, String desc,
                          String before, String after, Long operatorId, String operatorName) {
        CollabTaskLog log = logPort.create();
        log.setTaskId(taskId);
        log.setActionType(actionType);
        log.setActionDesc(desc);
        log.setBeforeValue(before);
        log.setAfterValue(after);
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setCreateTime(LocalDateTime.now());
        logPort.insert(log);
    }

    private String describe(CollabTask po) {
        return po.getTitle() + (po.getProgress() == null ? "" : "|进度" + po.getProgress());
    }

    private String generateTaskNo() {
        // 雪花 ID 后缀替代毫秒时间戳（P0-10）：并发创建不再撞 uk_collab_task_no
        return "CT" + IdWorker.getId();
    }

    private boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /** 协作者条目（返回给前端） */
    public record WorkerItem(Long userId, String userName, String roleType) {
    }

    /** 按人阅读回执条目（P1-06） */
    public record ReadReceiptItem(Long userId, Integer readFlag, LocalDateTime readTime) {
    }

    /** 依赖条目 */
    public record DependencyItem(Long id, Long taskId, String depType) {
        DependencyItem(CollabTaskDependency d) {
            this(d.getId(), d.getTaskId(), d.getDepType());
        }
    }
}