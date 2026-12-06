package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.event.TaskSyncBackEvent;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.OaTaskAutomationService;
import org.flowengine.oaproject.task.application.service.OaTaskConfigService;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.*;
import org.flowengine.oaproject.task.infrastructure.mapper.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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

    private final CollabTaskMapper taskMapper;
    private final CollabTaskMemberMapper memberMapper;
    private final CollabTaskDependencyMapper dependencyMapper;
    private final CollabTaskFavoriteMapper favoriteMapper;
    private final CollabTaskLogMapper logMapper;
    private final CollabTaskReadMapper readMapper;
    private final CollabTaskChecklistMapper checklistMapper;
    private final CollabTaskRelationMapper relationMapper;
    private final OaTaskPermService taskPermService;
    private final OaTaskNotifyService notifyService;
    private final OaTaskConfigService configService;
    private final OaTaskAutomationService automationService;
    private final OaTaskCalendarSync calendarSync;
    /** 任务中心反向同步：同步副本的编辑/删除回写 CRM / PM 原系统 */
    private final ApplicationEventPublisher eventPublisher;

    public OaTaskServiceImpl(CollabTaskMapper taskMapper,
                             CollabTaskMemberMapper memberMapper,
                             CollabTaskDependencyMapper dependencyMapper,
                             CollabTaskFavoriteMapper favoriteMapper,
                             CollabTaskLogMapper logMapper,
                             CollabTaskReadMapper readMapper,
                             CollabTaskChecklistMapper checklistMapper,
                             CollabTaskRelationMapper relationMapper,
                             OaTaskPermService taskPermService,
                             OaTaskNotifyService notifyService,
                             OaTaskConfigService configService,
                             OaTaskAutomationService automationService,
                             OaTaskCalendarSync calendarSync,
                             ApplicationEventPublisher eventPublisher) {
        this.taskMapper = taskMapper;
        this.memberMapper = memberMapper;
        this.dependencyMapper = dependencyMapper;
        this.favoriteMapper = favoriteMapper;
        this.logMapper = logMapper;
        this.readMapper = readMapper;
        this.checklistMapper = checklistMapper;
        this.relationMapper = relationMapper;
        this.taskPermService = taskPermService;
        this.notifyService = notifyService;
        this.configService = configService;
        this.automationService = automationService;
        this.calendarSync = calendarSync;
        this.eventPublisher = eventPublisher;
    }

    /**
     * 同步副本写操作回写原系统（20261130）。
     *
     * <p>只有 source=CRM/PM 且带 sourceId 的副本才回写；任务中心原生任务没有来源，直接跳过。
     * 回写失败只记日志，不影响工作台本身的保存结果。
     */
    private void publishBackSync(CollabTaskPO po, String action, Long userId, String userName) {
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
        Page<CollabTaskPO> page = new Page<>(query.pageNoValue(), query.pageSizeValue());
        LambdaQueryWrapper<CollabTaskPO> qw = new LambdaQueryWrapper<>();
        if (hasText(query.keyword())) {
            qw.and(w -> w.like(CollabTaskPO::getTitle, query.keyword())
                    .or().like(CollabTaskPO::getDescription, query.keyword()));
        }
        qw.eq(query.status() != null, CollabTaskPO::getStatus, query.status());
        qw.eq(query.priority() != null, CollabTaskPO::getPriority, query.priority());
        qw.eq(query.projectId() != null, CollabTaskPO::getProjectId, query.projectId());
        // 按关联业务取数（客户 / 项目 / 合同等模块的任务面板与任务中心同源）
        applyBizFilters(qw, query);
        qw.eq(query.ownerId() != null, CollabTaskPO::getOwnerId, query.ownerId());
        qw.eq(query.creatorId() != null, CollabTaskPO::getCreatorId, query.creatorId());
        // 截止日期范围：起/止分别用 ge/le，避免 eq 连到同一字段导致范围恒空
        qw.ge(query.dueStart() != null, CollabTaskPO::getDueDate, query.dueStart());
        qw.le(query.dueEnd() != null, CollabTaskPO::getDueDate, query.dueEnd());
        if (hasText(query.tag())) {
            qw.like(CollabTaskPO::getTags, query.tag());
        }
        // P1-10：补齐原被前端 toQuery 丢弃的筛选条件
        applyAdvancedFilters(qw, query);
        // 数据范围服务端强制（P0-05）：原主查询全量返回，
        // MEMBER=self 的矩阵只在前端展示用，抓包即可越权读全员任务
        applyDataScope(qw);
        applyOrdering(qw, query);
        Page<CollabTaskPO> result = taskMapper.selectPage(page, qw);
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
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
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
        CollabTaskPO po = taskMapper.selectOne(
                new LambdaQueryWrapper<CollabTaskPO>().eq(CollabTaskPO::getTaskNo, taskNo));
        if (po == null) {
            throw new ServiceException("任务不存在: taskNo=" + taskNo);
        }
        assertViewAccess(po);
        return maskedVO(po);
    }

    /**
     * 按来源 + 来源任务 ID 查同步副本主键（20261206-chenweihua）。
     *
     * <p>同步是幂等的 (source, source_id) 唯一口径，历史数据未同步时返回 null，
     * 由模块详情入口先补同步再重试；来源 ID 非法（非数字）直接按未找到处理。
     */
    @Override
    public Long getIdBySource(String source, String sourceId) {
        if (source == null || source.isBlank() || sourceId == null || sourceId.isBlank()) {
            return null;
        }
        Long sid;
        try {
            sid = Long.valueOf(sourceId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
        CollabTaskPO po = taskMapper.selectOne(new LambdaQueryWrapper<CollabTaskPO>()
                .eq(CollabTaskPO::getSource, source.trim().toUpperCase(Locale.ROOT))
                .eq(CollabTaskPO::getSourceId, sid)
                .last("limit 1"));
        if (po == null) {
            return null;
        }
        assertViewAccess(po);
        return po.getId();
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
        CollabTaskPO parent = requireTask(taskId, "任务不存在: id=" + taskId);
        assertViewAccess(parent);
        Long uid = currentUserId();
        boolean hideCost = !taskPermService.canViewField(uid, "cost");
        boolean hideProject = !taskPermService.canViewField(uid, "project");
        return taskMapper.selectList(new LambdaQueryWrapper<CollabTaskPO>()
                        .eq(CollabTaskPO::getParentId, taskId)
                        .orderByAsc(CollabTaskPO::getSortOrder)
                        .orderByAsc(CollabTaskPO::getId))
                .stream()
                .map(po -> TaskConverter.maskSensitive(TaskConverter.toVO(po), hideCost, hideProject))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createTask(OaTaskCreateDTO dto, Long userId, String userName) {
        CollabTaskPO po = new CollabTaskPO();
        po.setTitle(dto.title());
        po.setDescription(dto.description());
        po.setType(dto.type());
        po.setCategory(dto.category());
        po.setPriority(dto.priority() == null ? 2 : dto.priority());
        int status = dto.status() == null ? OaTaskStatus.PENDING : dto.status();
        po.setStatus(status);
        po.setProjectId(dto.projectId());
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
        po.setCustomFields(configService.validateCustomFields(dto.projectId(), dto.customFields()));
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
            CollabTaskPO parent = taskMapper.selectById(dto.parentId());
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
        taskMapper.insert(po);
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
    @Transactional(rollbackFor = Exception.class)
    public void updateTask(OaTaskUpdateDTO dto, Long userId, String userName) {
        CollabTaskPO po = requireTask(dto.id(), "任务不存在: id=" + dto.id());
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
            CollabTaskPO parent = requireTask(dto.parentId(), "父任务不存在: id=" + dto.parentId());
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
        taskMapper.updateById(po);
        publishBackSync(po, "UPSERT", userId, userName);
        writeLog(po.getId(), "update", "更新任务", before, describe(po), userId, userName);
        // P2-15：日期/负责人变化同步日程
        calendarSync.sync(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTask(Long id, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        LocalDateTime now = LocalDateTime.now();
        // 整棵子树递归软删（P0-09）：原只删直接子任务，
        // 5 层嵌套下孙任务成孤儿；成员/依赖按子树全量清理，避免悬空引用
        List<Long> subtreeIds = taskMapper.selectSubtreeIds(id);
        // MP 逻辑删除仅置 del_flag=1，不填充删除人/删除时间；此处显式一并写入，
        // 保证回收站视图 delete_time 排序与 deleteBy/deleteTime 展示正常（B-P1-03）
        updateSoftDelete(id, userId, now);
        publishBackSync(po, "DELETE", userId, userName);
        // 子树中可能还有其它模块的同步副本：工作台整棵软删时逐个回写，避免原系统留下孤儿任务
        for (Long childId : subtreeIds) {
            publishBackSync(taskMapper.selectById(childId), "DELETE", userId, userName);
        }
        taskMapper.softDeleteSubtree(id, userId);
        List<Long> allIds = new ArrayList<>(subtreeIds);
        allIds.add(id);
        memberMapper.delete(new LambdaQueryWrapper<CollabTaskMemberPO>().in(CollabTaskMemberPO::getTaskId, allIds));
        dependencyMapper.delete(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                .in(CollabTaskDependencyPO::getTaskId, allIds)
                .or().in(CollabTaskDependencyPO::getTargetTaskId, allIds));
        writeLog(id, "delete", "删除任务", po.getTitle(), null, userId, userName);
    }

    /** 软删单个任务：置 del_flag=1 同时写入删除人/删除时间。 */
    private void updateSoftDelete(Long id, Long userId, LocalDateTime now) {
        CollabTaskPO updateVal = new CollabTaskPO();
        updateVal.setDeleteBy(userId);
        updateVal.setDeleteTime(now);
        taskMapper.update(updateVal, new LambdaUpdateWrapper<CollabTaskPO>()
                .eq(CollabTaskPO::getId, id)
                .set(CollabTaskPO::getDelFlag, 1));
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
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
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
        taskMapper.updateById(po);
        if (Objects.equals(before, OaTaskStatus.COMPLETED)) {
            // 重开：清除完成标记。updateById 默认忽略 null 字段，必须显式 set null
            taskMapper.update(null, new LambdaUpdateWrapper<CollabTaskPO>()
                    .eq(CollabTaskPO::getId, id)
                    .set(CollabTaskPO::getCompleteTime, null)
                    .set(CollabTaskPO::getActualEnd, null));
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
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        // 先取旧值再更新，保证日志 before/after 反映真实前后值（§13.8 diff）
        Integer before = po.getProgress();
        po.setProgress(progress);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
        publishBackSync(po, "UPSERT", userId, userName);
        writeLog(id, "progress", "更新进度", before == null ? "" : String.valueOf(before), String.valueOf(progress), userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finishTask(Long id, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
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
        taskMapper.updateById(po);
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
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        notifyUsers(po, List.of(po.getCreatorId(), po.getOwnerId()), "accept", "任务待验收",
                "「" + po.getTitle() + "」已提交验收，请及时处理", 2, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectTask(Long id, String reason, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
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
        taskMapper.updateById(po);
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
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        Long before = po.getOwnerId();
        po.setOwnerId(executorId);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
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
        List<CollabTaskPO> all = loadAll(query);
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
        List<CollabTaskPO> all = loadAll(query);
        // 批量加载全部任务的依赖并按 taskId 分组，避免每条任务的 N+1 查询
        List<Long> ids = all.stream().map(CollabTaskPO::getId).collect(Collectors.toList());
        Map<Long, List<CollabTaskDependencyPO>> depsByTask = dependencyMapper.selectList(
                        new LambdaQueryWrapper<CollabTaskDependencyPO>()
                                .in(!ids.isEmpty(), CollabTaskDependencyPO::getTaskId, ids)
                                .orderByAsc(CollabTaskDependencyPO::getCreateTime))
                .stream()
                .collect(Collectors.groupingBy(CollabTaskDependencyPO::getTaskId));

        List<GanttTaskVO> result = new ArrayList<>();
        for (CollabTaskPO po : all) {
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
        List<CollabTaskPO> all = loadAll(query);
        List<TaskTreeVO> roots = new ArrayList<>();
        for (CollabTaskPO po : all) {
            if (po.getParentId() == null) {
                roots.add(buildTree(po, all));
            }
        }
        roots.sort(Comparator.comparing(TaskTreeVO::id));
        return roots;
    }

    private TaskTreeVO buildTree(CollabTaskPO node, List<CollabTaskPO> all) {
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
        LambdaQueryWrapper<CollabTaskPO> qw = new LambdaQueryWrapper<>();
        qw.eq(projectId != null, CollabTaskPO::getProjectId, projectId);
        applyDataScope(qw);
        return statistics(qw);
    }

    @Override
    public OaTaskStatisticsVO getMyTaskStatistics(Long userId) {
        LambdaQueryWrapper<CollabTaskPO> qw = new LambdaQueryWrapper<>();
        qw.and(w -> w.eq(CollabTaskPO::getOwnerId, userId)
                .or().eq(CollabTaskPO::getCreatorId, userId));
        return statistics(qw);
    }

    // ==================== 阅读 / 复制 / 移动 / 层级 ====================

    @Override
    public void markAsRead(Long id, Long userId) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        // P1-06：按人回执（权威）；任务级 read_flag 保留兼容旧展示，不再作为已读判据
        CollabTaskReadPO receipt = readMapper.selectOne(new LambdaQueryWrapper<CollabTaskReadPO>()
                .eq(CollabTaskReadPO::getTaskId, id)
                .eq(CollabTaskReadPO::getUserId, userId));
        if (receipt == null) {
            receipt = new CollabTaskReadPO();
            receipt.setTaskId(id);
            receipt.setUserId(userId);
            receipt.setReadFlag(1);
            receipt.setReadTime(LocalDateTime.now());
            receipt.setCreateTime(LocalDateTime.now());
            readMapper.insert(receipt);
        } else if (!Objects.equals(receipt.getReadFlag(), 1)) {
            receipt.setReadFlag(1);
            receipt.setReadTime(LocalDateTime.now());
            readMapper.updateById(receipt);
        }
        po.setReadFlag(1);
        taskMapper.updateById(po);
        writeLog(id, "read", "标记已读", null, String.valueOf(userId), userId, "");
    }

    @Override
    public List<Object> getReadReceipts(Long taskId) {
        requireTask(taskId, "任务不存在: id=" + taskId);
        return readMapper.selectList(new LambdaQueryWrapper<CollabTaskReadPO>()
                        .eq(CollabTaskReadPO::getTaskId, taskId)
                        .orderByAsc(CollabTaskReadPO::getCreateTime))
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
        CollabTaskPO src = requireTask(id, "任务不存在: id=" + id);
        // BFS 收集源子树（含根），逐层复制并记录 旧ID→新ID 映射
        Map<Long, Long> idMap = new HashMap<>();
        List<CollabTaskPO> level = List.of(src);
        Long newRootId = null;
        while (!level.isEmpty()) {
            List<CollabTaskPO> next = new ArrayList<>();
            for (CollabTaskPO node : level) {
                CollabTaskPO copy = new CollabTaskPO();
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
                taskMapper.insert(copy);
                idMap.put(node.getId(), copy.getId());
                if (Objects.equals(node.getId(), id)) {
                    newRootId = copy.getId();
                }
                // 成员随 copy（负责人重置为操作人，其余参与成员保留）
                List<CollabTaskMemberPO> members = memberMapper.selectList(new LambdaQueryWrapper<CollabTaskMemberPO>()
                        .eq(CollabTaskMemberPO::getTaskId, node.getId()));
                for (CollabTaskMemberPO m : members) {
                    if ("owner".equals(m.getRoleType())) {
                        saveMember(copy.getId(), userId, userName, "owner");
                    } else {
                        saveMember(copy.getId(), m.getUserId(), m.getUserName(), m.getRoleType());
                    }
                }
                if (withChildren) {
                    next.addAll(taskMapper.selectList(new LambdaQueryWrapper<CollabTaskPO>()
                            .eq(CollabTaskPO::getParentId, node.getId())));
                }
            }
            level = next;
        }
        // 检查项随 copy：taskId/subTaskId 都映射到新树
        List<Long> sourceIds = new ArrayList<>(idMap.keySet());
        List<CollabTaskChecklistPO> items = checklistMapper.selectList(new LambdaQueryWrapper<CollabTaskChecklistPO>()
                .in(CollabTaskChecklistPO::getTaskId, sourceIds));
        for (CollabTaskChecklistPO item : items) {
            CollabTaskChecklistPO ci = new CollabTaskChecklistPO();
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
            checklistMapper.insert(ci);
        }
        // 副本根节点 rootId 指向自身（子树 rootId 在插入时未设，统一回填）
        if (newRootId != null) {
            taskMapper.update(null, new LambdaUpdateWrapper<CollabTaskPO>()
                    .in(CollabTaskPO::getId, idMap.values())
                    .set(CollabTaskPO::getRootId, newRootId));
        }
        writeLog(newRootId, "copy", withChildren ? "复制任务（含子树/检查项/成员）" : "复制任务",
                String.valueOf(id), String.valueOf(newRootId), userId, userName);
        return newRootId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveToProject(Long id, Long projectId, String projectName, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        Long before = po.getProjectId();
        po.setProjectId(projectId);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
        writeLog(id, "move", "移动项目", String.valueOf(before), String.valueOf(projectId), userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void convertToChildTask(Long id, Long parentId, Long userId, String userName) {
        CollabTaskPO child = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(child, userId);
        CollabTaskPO parent = requireTask(parentId, "父任务不存在: id=" + parentId);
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
        taskMapper.updateById(child);
        refreshSubtree(id, childLevel, child.getRootId());
        writeLog(id, "toChild", "转为子任务", String.valueOf(id), String.valueOf(parentId), userId, userName);
    }

    @Override
    public void upgradeToParentTask(Long id, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        po.setParentId(null);
        po.setRootId(null);
        po.setLevel(1);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
        // 脱离子树后，后代的根改为自身（：原实现后代 rootId 仍指向旧根）
        refreshSubtree(id, 1, id);
        writeLog(id, "toParent", "升级为父任务", null, null, userId, userName);
    }

    // ==================== 协作者 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addTeamWorker(Long id, String userIds, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        for (Long uid : TaskConverter.toLongList(userIds)) {
            saveMember(id, uid, null, "teamworker");
        }
        writeLog(id, "teamworker", "添加协作者", null, userIds, userId, userName);
    }

    @Override
    public void deleteTeamWorker(Long id, Long workerId, String userName) {
        // 接口签名无操作人参数，取登录态做归属校验（与 addTeamWorker 同口径）
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, currentUserId());
        memberMapper.delete(new LambdaQueryWrapper<CollabTaskMemberPO>()
                .eq(CollabTaskMemberPO::getTaskId, id)
                .eq(CollabTaskMemberPO::getUserId, workerId));
        // 补操作日志：移除协作者（操作人ID取登录态）
        writeLog(id, "teamworker", "移除协作者", null, String.valueOf(workerId), currentUserId(), userName);
    }

    @Override
    public List<Object> getTeamWorkerList(Long taskId) {
        return memberMapper.selectList(new LambdaQueryWrapper<CollabTaskMemberPO>()
                        .eq(CollabTaskMemberPO::getTaskId, taskId)
                        .orderByAsc(CollabTaskMemberPO::getCreateTime))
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
        if (dependencyMapper.selectCount(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                .eq(CollabTaskDependencyPO::getTaskId, id)
                .eq(CollabTaskDependencyPO::getTargetTaskId, predecessorId)) > 0) {
            return;
        }
        CollabTaskDependencyPO dep = new CollabTaskDependencyPO();
        dep.setTaskId(id);
        dep.setTargetTaskId(predecessorId);
        dep.setDepType(type);
        dep.setLagDays(lagDays == null || lagDays < 0 ? 0 : lagDays);
        dependencyMapper.insert(dep);
        // 补操作日志：新增前置任务（操作人ID取登录态）
        writeLog(id, "predecessor", "新增前置任务", null, String.valueOf(predecessorId), currentUserId(), userName);
    }

    @Override
    public void deletePredecessor(Long id, Long predecessorId) {
        dependencyMapper.delete(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                .eq(CollabTaskDependencyPO::getTaskId, id)
                .eq(CollabTaskDependencyPO::getTargetTaskId, predecessorId));
        // 补操作日志：删除前置任务（操作人取登录态）
        writeLog(id, "predecessor", "删除前置任务", String.valueOf(predecessorId), null,
                currentUserId(), LoginHelper.getUsername());
    }

    @Override
    public List<Object> getPredecessorList(Long taskId) {
        return dependencyMapper.selectList(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                        .eq(CollabTaskDependencyPO::getTaskId, taskId)
                        .orderByAsc(CollabTaskDependencyPO::getCreateTime))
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
        return dependencyMapper.selectList(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                        .eq(CollabTaskDependencyPO::getTargetTaskId, taskId)
                        .orderByAsc(CollabTaskDependencyPO::getCreateTime))
                .stream().map(d -> new DependencyItem(d.getId(), d.getTaskId(), d.getDepType()))
                .collect(Collectors.toList());
    }

    // ==================== 收藏 ====================

    @Override
    public List<OaTaskVO> getFavoriteTasks(Long userId) {
        List<Long> taskIds = favoriteMapper.selectList(new LambdaQueryWrapper<CollabTaskFavoritePO>()
                        .eq(CollabTaskFavoritePO::getUserId, userId))
                .stream().map(CollabTaskFavoritePO::getTaskId).collect(Collectors.toList());
        if (taskIds.isEmpty()) {
            return List.of();
        }
        boolean hideCost = !taskPermService.canViewField(userId, "cost");
        boolean hideProject = !taskPermService.canViewField(userId, "project");
        return taskMapper.selectBatchIds(taskIds).stream()
                .map(po -> TaskConverter.maskSensitive(TaskConverter.toVO(po), hideCost, hideProject))
                .collect(Collectors.toList());
    }

    @Override
    public void addFavorite(Long id, Long userId) {
        requireTask(id, "任务不存在: id=" + id);
        if (favoriteMapper.selectCount(new LambdaQueryWrapper<CollabTaskFavoritePO>()
                .eq(CollabTaskFavoritePO::getTaskId, id)
                .eq(CollabTaskFavoritePO::getUserId, userId)) == 0) {
            CollabTaskFavoritePO f = new CollabTaskFavoritePO();
            f.setTaskId(id);
            f.setUserId(userId);
            f.setCreateTime(LocalDateTime.now());
            favoriteMapper.insert(f);
            // 补操作日志：收藏任务（仅实际新增时留痕）
            writeLog(id, "favorite", "收藏任务", null, null, userId, LoginHelper.getUsername());
        }
    }

    @Override
    public void removeFavorite(Long id, Long userId) {
        favoriteMapper.delete(new LambdaQueryWrapper<CollabTaskFavoritePO>()
                .eq(CollabTaskFavoritePO::getTaskId, id)
                .eq(CollabTaskFavoritePO::getUserId, userId));
        // 补操作日志：取消收藏
        writeLog(id, "favorite", "取消收藏", null, null, userId, LoginHelper.getUsername());
    }

    @Override
    public boolean isFavorite(Long id, Long userId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<CollabTaskFavoritePO>()
                .eq(CollabTaskFavoritePO::getTaskId, id)
                .eq(CollabTaskFavoritePO::getUserId, userId)) > 0;
    }

    // ==================== 内部工具 ====================

    /**
     * P1-02 事件通知：给指定用户发站内信（去重、排除操作人）。
     * 通知是旁路副作用：失败只记错误日志，不回滚主操作（任务写成功但通知失败时，
     * 用户仍能在通知中心看到历史，而主操作回滚会造成「改了又没改」的更坏体验）。
     */
    private void notifyUsers(CollabTaskPO po, List<Long> userIds, String bizType,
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
    private void notifyTaskRelated(CollabTaskPO po, String bizType, String title, String content,
                                   int level, Long excludeUserId) {
        List<Long> related = new ArrayList<>();
        related.add(po.getOwnerId());
        related.add(po.getCreatorId());
        related.addAll(TaskConverter.toLongList(po.getParticipantIds()));
        notifyUsers(po, related, bizType, title, content, level, excludeUserId);
    }

    /** P1-05：前置任务完成 → 通知后继任务负责人可以启动 */
    private void notifySuccessorOwners(CollabTaskPO completed, Long excludeUserId) {
        List<CollabTaskDependencyPO> successors = dependencyMapper.selectList(
                new LambdaQueryWrapper<CollabTaskDependencyPO>()
                        .eq(CollabTaskDependencyPO::getTargetTaskId, completed.getId()));
        for (CollabTaskDependencyPO dep : successors) {
            CollabTaskPO succ = taskMapper.selectById(dep.getTaskId());
            if (succ != null) {
                notifyUsers(succ, List.of(succ.getOwnerId()), "unblock", "前置任务已完成",
                        "「" + completed.getTitle() + "」已完成，你的任务「" + succ.getTitle() + "」可以启动了",
                        1, excludeUserId);
            }
        }
    }

    /** P1-06：为负责人/参与人/抄送人补应读名单（幂等，已存在不覆盖已读状态） */
    private void ensureReadReceipts(CollabTaskPO po) {
        Set<Long> users = new HashSet<>();
        if (po.getOwnerId() != null) {
            users.add(po.getOwnerId());
        }
        users.addAll(TaskConverter.toLongList(po.getParticipantIds()));
        users.addAll(TaskConverter.toLongList(po.getCcIds()));
        for (Long uid : users) {
            if (readMapper.selectCount(new LambdaQueryWrapper<CollabTaskReadPO>()
                    .eq(CollabTaskReadPO::getTaskId, po.getId())
                    .eq(CollabTaskReadPO::getUserId, uid)) == 0) {
                CollabTaskReadPO r = new CollabTaskReadPO();
                r.setTaskId(po.getId());
                r.setUserId(uid);
                r.setReadFlag(0);
                r.setCreateTime(LocalDateTime.now());
                readMapper.insert(r);
            }
        }
    }

    /** P1-05：FS 前置未完成时禁止开始（列出阻塞任务标题） */
    private void assertPredecessorsCompleted(CollabTaskPO po) {
        List<CollabTaskDependencyPO> deps = dependencyMapper.selectList(
                new LambdaQueryWrapper<CollabTaskDependencyPO>()
                        .eq(CollabTaskDependencyPO::getTaskId, po.getId()));
        List<String> blockers = new ArrayList<>();
        for (CollabTaskDependencyPO dep : deps) {
            String type = dep.getDepType() == null ? "FS" : dep.getDepType();
            if (!"FS".equals(type)) {
                continue;
            }
            CollabTaskPO pre = taskMapper.selectById(dep.getTargetTaskId());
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
            dependencyMapper.selectList(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                            .eq(CollabTaskDependencyPO::getTaskId, cur))
                    .forEach(d -> stack.add(d.getTargetTaskId()));
        }
    }

    private CollabTaskPO requireTask(Long id, String msg) {
        CollabTaskPO po = taskMapper.selectById(id);
        if (po == null) {
            throw new ServiceException(msg);
        }
        return po;
    }

    /**
     * 任务写操作归属校验：SYSTEM/LEADER 放行；否则需为创建人、负责人、参与者或任务成员，
     * 防止仅持 task:task:edit 等全局权限点的任意登录用户跨任务改/删/完成/指派。
     */
    private void assertTaskCollaborator(CollabTaskPO po, Long userId) {
        if (userId == null) {
            throw new ServiceException("未登录或登录已过期");
        }
        if (isPrivileged(userId) || isCollaborator(po, userId)) {
            return;
        }
        throw new ServiceException("无权操作该任务：仅任务创建人、负责人或成员可操作");
    }

    /** 读操作可见性：写归属之外再放行抄送人（抄送只读不可写）；PM 同步副本跟随项目任务本身可见性 */
    private void assertViewAccess(CollabTaskPO po) {
        Long uid = currentUserId();
        if (isPrivileged(uid) || isCollaborator(po, uid) || inIdCsv(po.getCcIds(), uid) || isPmSyncCopy(po)) {
            return;
        }
        throw new ServiceException("无权查看该任务：仅任务相关人或管理者可查看");
    }

    /**
     * PM 同步副本放行查看（20261206-chenweihua）。
     *
     * <p>项目任务页/看板/甘特/日历的详情入口已统一到任务中心详情页，能打开这些入口的用户
     * 本身已具备项目任务查询权限（pm:task:query），任务中心不再按副本成员归属二次拦截；
     * 写操作仍走 assertWritableAccess 的成员校验，不会因此获得编辑权。
     */
    private boolean isPmSyncCopy(CollabTaskPO po) {
        return "PM".equalsIgnoreCase(po.getSource());
    }

    private boolean isPrivileged(Long userId) {
        String role = taskPermService.roleOf(userId);
        return OaTaskPermService.ROLE_SYSTEM.equals(role) || OaTaskPermService.ROLE_LEADER.equals(role);
    }

    private boolean isCollaborator(CollabTaskPO po, Long userId) {
        return Objects.equals(po.getCreatorId(), userId)
                || Objects.equals(po.getCreateBy(), userId)
                || Objects.equals(po.getOwnerId(), userId)
                || inIdCsv(po.getParticipantIds(), userId)
                || memberMapper.selectCount(new LambdaQueryWrapper<CollabTaskMemberPO>()
                        .eq(CollabTaskMemberPO::getTaskId, po.getId())
                        .eq(CollabTaskMemberPO::getUserId, userId)) > 0;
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
    private void applyDataScope(LambdaQueryWrapper<CollabTaskPO> qw) {
        Long uid = currentUserId();
        String kind = taskPermService.scopeOf(uid).dataScope();
        if ("all".equals(kind)) {
            return;
        }
        List<Long> deptIds = taskPermService.scopeDeptIds(uid);
        String pad = "%," + uid + ",%";
        qw.and(w -> {
            w.eq(CollabTaskPO::getOwnerId, uid)
                    .or().eq(CollabTaskPO::getCreatorId, uid)
                    .or().apply("(',' || COALESCE(participant_ids, '') || ',') LIKE {0}", pad)
                    .or().apply("(',' || COALESCE(cc_ids, '') || ',') LIKE {0}", pad)
                    .or().apply("EXISTS (SELECT 1 FROM collab_task_member m WHERE m.task_id = collab_task.id AND m.user_id = {0})", uid);
            if (!deptIds.isEmpty()) {
                w.or().in(CollabTaskPO::getDeptId, deptIds);
            }
        });
    }

    /** 单条 VO 脱敏入口（详情/按编号查询用） */
    private OaTaskVO maskedVO(CollabTaskPO po) {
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
            CollabTaskPO p = taskMapper.selectById(cursor);
            cursor = p == null ? null : p.getParentId();
        }
    }

    /** 子树深度（含根，BFS 逐层；超过 5 提前返回供上层拒绝） */
    private int subtreeDepth(Long rootId) {
        int depth = 1;
        List<Long> level = List.of(rootId);
        while (depth <= 5) {
            List<Long> next = taskMapper.selectList(new LambdaQueryWrapper<CollabTaskPO>()
                            .in(CollabTaskPO::getParentId, level))
                    .stream().map(CollabTaskPO::getId).collect(Collectors.toList());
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
            List<CollabTaskPO> children = taskMapper.selectList(new LambdaQueryWrapper<CollabTaskPO>()
                    .in(CollabTaskPO::getParentId, parents));
            if (children.isEmpty()) {
                return;
            }
            level++;
            final int childLevel = level;
            taskMapper.update(null, new LambdaUpdateWrapper<CollabTaskPO>()
                    .in(CollabTaskPO::getParentId, parents)
                    .set(CollabTaskPO::getLevel, childLevel)
                    .set(CollabTaskPO::getRootId, rootIdValue));
            parents = children.stream().map(CollabTaskPO::getId).collect(Collectors.toList());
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

    private List<CollabTaskPO> loadAll(OaTaskQueryDTO query) {
        LambdaQueryWrapper<CollabTaskPO> qw = new LambdaQueryWrapper<>();
        qw.eq(query != null && query.status() != null, CollabTaskPO::getStatus, query == null ? null : query.status());
        qw.eq(query != null && query.projectId() != null, CollabTaskPO::getProjectId, query == null ? null : query.projectId());
        applyBizFilters(qw, query);
        qw.eq(query != null && query.ownerId() != null, CollabTaskPO::getOwnerId, query == null ? null : query.ownerId());
        applyAdvancedFilters(qw, query);
        applyDataScope(qw);
        qw.orderByAsc(CollabTaskPO::getSortOrder).orderByAsc(CollabTaskPO::getId);
        return taskMapper.selectList(qw);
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
    private void applyBizFilters(LambdaQueryWrapper<CollabTaskPO> qw, OaTaskQueryDTO q) {
        if (q == null) {
            return;
        }
        qw.eq(hasText(q.source()), CollabTaskPO::getSource, q.source());
        if (!hasText(q.bizType()) && q.bizId() == null) {
            return;
        }
        qw.and(w -> {
            w.eq(hasText(q.bizType()), CollabTaskPO::getBizType, q.bizType())
                    .eq(q.bizId() != null, CollabTaskPO::getBizId, q.bizId());
            if ("project".equalsIgnoreCase(q.bizType()) && q.bizId() != null) {
                w.or().eq(CollabTaskPO::getProjectId, q.bizId());
            }
        });
    }

    /** P1-10 高级筛选：仅逾期/仅阻塞/风险/类型/父任务（阻塞=风险级≥3，与甘特 bar-blocked 同口径） */
    private void applyAdvancedFilters(LambdaQueryWrapper<CollabTaskPO> qw, OaTaskQueryDTO q) {
        if (q == null) {
            return;
        }
        if (Boolean.TRUE.equals(q.overdueOnly())) {
            qw.lt(CollabTaskPO::getDueDate, LocalDateTime.now())
                    .notIn(CollabTaskPO::getStatus, OaTaskStatus.COMPLETED, OaTaskStatus.CANCELLED, OaTaskStatus.CLOSED);
        }
        if (Boolean.TRUE.equals(q.blockedOnly())) {
            qw.ge(CollabTaskPO::getRiskLevel, 3);
        }
        if (Boolean.TRUE.equals(q.riskOnly())) {
            qw.ge(CollabTaskPO::getRiskLevel, 2);
        }
        if (hasText(q.type())) {
            qw.eq(CollabTaskPO::getType, q.type());
        }
        qw.eq(q.parentId() != null, CollabTaskPO::getParentId, q.parentId());
    }

    /** 排序字段白名单（防注入）：未指定/非法字段回退创建时间倒序 */
    private static final Map<String, com.baomidou.mybatisplus.core.toolkit.support.SFunction<CollabTaskPO, ?>> ORDER_FIELDS =
            Map.of(
                    "createTime", CollabTaskPO::getCreateTime,
                    "dueDate", CollabTaskPO::getDueDate,
                    "planEnd", CollabTaskPO::getPlanEnd,
                    "priority", CollabTaskPO::getPriority,
                    "progress", CollabTaskPO::getProgress,
                    "status", CollabTaskPO::getStatus
            );

    private void applyOrdering(LambdaQueryWrapper<CollabTaskPO> qw, OaTaskQueryDTO query) {
        // ORDER_FIELDS 是 Map.of 不可变 Map，get(null) 会直接抛
        // NullPointerException（JDK ImmutableCollections.probe 的 pk 空指针）。前端不传
        // orderBy 时 query.orderBy() 为 null，必须先判空再查白名单，null 回退默认排序。
        String orderBy = query == null ? null : query.orderBy();
        com.baomidou.mybatisplus.core.toolkit.support.SFunction<CollabTaskPO, ?> col =
                orderBy == null ? null : ORDER_FIELDS.get(orderBy);
        if (col == null) {
            qw.orderByDesc(CollabTaskPO::getCreateTime);
            return;
        }
        qw.orderBy(true, "asc".equalsIgnoreCase(query.orderDir()), col);
    }

    private OaTaskStatisticsVO statistics(LambdaQueryWrapper<CollabTaskPO> base) {
        // 单次查询按范围(taskId/projectId/ownerId)加载任务，内存聚合统计；
        // 避免原先 4 次 selectCount + 1 次 selectList 的 5 次 DB 往返
        //（逻辑删除已由 MP 自动追加 del_flag=0，overdue 依赖完整集合在内存判定）
        List<CollabTaskPO> all = taskMapper.selectList(base.clone());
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

    private boolean isOverdue(CollabTaskPO po) {
        return po.getDueDate() != null && po.getDueDate().isBefore(LocalDateTime.now())
                && !Objects.equals(po.getStatus(), OaTaskStatus.COMPLETED)
                && !Objects.equals(po.getStatus(), OaTaskStatus.CANCELLED)
                && !Objects.equals(po.getStatus(), OaTaskStatus.CLOSED);
    }

    private String riskClass(CollabTaskPO po) {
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
        if (memberMapper.selectCount(new LambdaQueryWrapper<CollabTaskMemberPO>()
                .eq(CollabTaskMemberPO::getTaskId, taskId)
                .eq(CollabTaskMemberPO::getUserId, userId)) > 0) {
            return;
        }
        CollabTaskMemberPO m = new CollabTaskMemberPO();
        m.setTaskId(taskId);
        m.setUserId(userId);
        m.setUserName(userName);
        m.setRoleType(roleType);
        m.setCreateTime(LocalDateTime.now());
        memberMapper.insert(m);
    }

    private void writeLog(Long taskId, String actionType, String desc,
                          String before, String after, Long operatorId, String operatorName) {
        CollabTaskLogPO log = new CollabTaskLogPO();
        log.setTaskId(taskId);
        log.setActionType(actionType);
        log.setActionDesc(desc);
        log.setBeforeValue(before);
        log.setAfterValue(after);
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setCreateTime(LocalDateTime.now());
        logMapper.insert(log);
    }

    private String describe(CollabTaskPO po) {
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
        DependencyItem(CollabTaskDependencyPO d) {
            this(d.getId(), d.getTaskId(), d.getDepType());
        }
    }
}