package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.*;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.*;
import org.flowengine.oaproject.task.infrastructure.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 协同任务服务实现（真实持久化，替代原脚手架空壳）
 *
 * <p>状态机流转校验统一走 {@link OaTaskStatus#canTransition}；
 * 所有写操作落 {@code collab_task_log} 审计留痕。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("oaProjectTaskServiceImpl")
public class OaTaskServiceImpl implements OaTaskService {

    private final CollabTaskMapper taskMapper;
    private final CollabTaskMemberMapper memberMapper;
    private final CollabTaskDependencyMapper dependencyMapper;
    private final CollabTaskFavoriteMapper favoriteMapper;
    private final CollabTaskLogMapper logMapper;
    private final OaTaskPermService taskPermService;

    public OaTaskServiceImpl(CollabTaskMapper taskMapper,
                             CollabTaskMemberMapper memberMapper,
                             CollabTaskDependencyMapper dependencyMapper,
                             CollabTaskFavoriteMapper favoriteMapper,
                             CollabTaskLogMapper logMapper,
                             OaTaskPermService taskPermService) {
        this.taskMapper = taskMapper;
        this.memberMapper = memberMapper;
        this.dependencyMapper = dependencyMapper;
        this.favoriteMapper = favoriteMapper;
        this.logMapper = logMapper;
        this.taskPermService = taskPermService;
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
        qw.eq(query.ownerId() != null, CollabTaskPO::getOwnerId, query.ownerId());
        qw.eq(query.creatorId() != null, CollabTaskPO::getCreatorId, query.creatorId());
        // 截止日期范围：起/止分别用 ge/le，避免 eq 连到同一字段导致范围恒空
        qw.ge(query.dueStart() != null, CollabTaskPO::getDueDate, query.dueStart());
        qw.le(query.dueEnd() != null, CollabTaskPO::getDueDate, query.dueEnd());
        if (hasText(query.tag())) {
            qw.like(CollabTaskPO::getTags, query.tag());
        }
        qw.orderByDesc(CollabTaskPO::getCreateTime);
        Page<CollabTaskPO> result = taskMapper.selectPage(page, qw);
        Page<OaTaskVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(result.getRecords().stream().map(TaskConverter::toVO).collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public OaTaskVO getTaskDetail(Long id) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        return TaskConverter.toVO(po);
    }

    @Override
    public OaTaskVO getTaskByTaskNo(String taskNo) {
        CollabTaskPO po = taskMapper.selectOne(
                new LambdaQueryWrapper<CollabTaskPO>().eq(CollabTaskPO::getTaskNo, taskNo));
        if (po == null) {
            throw new ServiceException("任务不存在: taskNo=" + taskNo);
        }
        return TaskConverter.toVO(po);
    }

    /**
     * 20261023-chenweihua：直接子任务查询。走 (parent_id) 单条件 + 与主表一致的排序，
     * 分解面板需要「按 sortOrder 稳定展示」，故与 getTreeView 的 createTime 排序刻意不同。
     */
    @Override
    public List<OaTaskVO> getChildren(Long taskId) {
        if (taskId == null) {
            return List.of();
        }
        return taskMapper.selectList(new LambdaQueryWrapper<CollabTaskPO>()
                        .eq(CollabTaskPO::getParentId, taskId)
                        .orderByAsc(CollabTaskPO::getSortOrder)
                        .orderByAsc(CollabTaskPO::getId))
                .stream()
                .map(TaskConverter::toVO)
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
        po.setPlanStart(dto.planStart());
        po.setPlanEnd(dto.planEnd());
        po.setDueDate(dto.dueDate());
        po.setEstHours(dto.estHours() == null ? 0 : dto.estHours());
        po.setWeight(dto.weight() == null ? 1 : dto.weight());
        po.setAcceptanceCriteria(dto.acceptanceCriteria());
        po.setTags(TaskConverter.joinString(dto.tags()));
        po.setParticipantIds(TaskConverter.joinLong(dto.participantIds()));
        po.setCcIds(TaskConverter.joinLong(dto.ccIds()));
        // 20261022-chenweihua：新增多选关联列（CSV）
        po.setProjectIds(TaskConverter.joinLong(dto.projectIds()));
        po.setGoalIds(TaskConverter.joinLong(dto.goalIds()));
        po.setAssigneeType("single");
        po.setLevel(1);
        po.setReadFlag(0);
        po.setProgress(0);
        po.setCreatorId(userId);
        // 20261022-chenweihua：负责人支持手选，未指定时回退为创建人（保持旧默认行为）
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
        // 20261022-chenweihua
        saveMember(po.getId(), ownerId, Objects.equals(ownerId, userId) ? userName : null, "owner");
        writeLog(po.getId(), "create", "创建任务", null, po.getTitle(), userId, userName);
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
        if (dto.parentId() != null) {
            po.setParentId(dto.parentId());
        }
        if (dto.projectId() != null) {
            po.setProjectId(dto.projectId());
        }
        if (dto.moduleId() != null) {
            po.setModuleId(dto.moduleId());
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
        // 20261022-chenweihua：详情可输入项 + 负责人手选 + 多选关联；update_time 仍由服务端自动维护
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
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
        writeLog(po.getId(), "update", "更新任务", before, describe(po), userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTask(Long id, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        LocalDateTime now = LocalDateTime.now();
        // MP 逻辑删除仅置 del_flag=1，不填充删除人/删除时间；此处显式一并写入，
        // 保证回收站视图 delete_time 排序与 deleteBy/deleteTime 展示正常（B-P1-03）
        updateSoftDelete(id, userId, now);
        // 级联软删子任务与相关资源
        updateSoftDeleteChildren(id, userId, now);
        memberMapper.delete(new LambdaQueryWrapper<CollabTaskMemberPO>().eq(CollabTaskMemberPO::getTaskId, id));
        dependencyMapper.delete(new LambdaQueryWrapper<CollabTaskDependencyPO>().eq(CollabTaskDependencyPO::getTaskId, id));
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

    /** 级联软删该任务的全部子任务（同样补充删除人/删除时间）。 */
    private void updateSoftDeleteChildren(Long parentId, Long userId, LocalDateTime now) {
        CollabTaskPO updateVal = new CollabTaskPO();
        updateVal.setDeleteBy(userId);
        updateVal.setDeleteTime(now);
        taskMapper.update(updateVal, new LambdaUpdateWrapper<CollabTaskPO>()
                .eq(CollabTaskPO::getParentId, parentId)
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
        if (!OaTaskStatus.canTransition(po.getStatus(), status)) {
            throw new ServiceException("非法状态流转: " + OaTaskStatus.nameOf(po.getStatus())
                    + " → " + OaTaskStatus.nameOf(status));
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
        // 原因并入 action_desc：日志表没有独立的 reason 列，加列要动迁移脚本，而这里只需要留痕展示
        String desc = (reason == null || reason.isBlank())
                ? "状态变更"
                : "状态变更：" + truncate(reason.trim(), 460);
        writeLog(id, "status", desc, OaTaskStatus.nameOf(before), OaTaskStatus.nameOf(status), userId, userName);
    }

    /**
     * 20261023-chenweihua action_desc 是 varchar(500)，用户手填的超长原因不截断会直接让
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
        // 先取旧值再更新，保证日志 before/after 反映真实前后值（§13.8 diff）
        Integer before = po.getProgress();
        po.setProgress(progress);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
        writeLog(id, "progress", "更新进度", before == null ? "" : String.valueOf(before), String.valueOf(progress), userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finishTask(Long id, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        assertTaskCollaborator(po, userId);
        updateTaskStatus(id, OaTaskStatus.COMPLETED, userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unfinishTask(Long id, Long userId, String userName) {
        updateTaskStatus(id, OaTaskStatus.IN_PROGRESS, userId, userName);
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
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectTask(Long id, String reason, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        if (!Objects.equals(po.getStatus(), OaTaskStatus.SUBMITTED)
                && !Objects.equals(po.getStatus(), OaTaskStatus.ACCEPTING)) {
            throw new ServiceException("仅待提交/待验收任务可驳回");
        }
        Integer before = po.getStatus();
        po.setStatus(OaTaskStatus.IN_PROGRESS);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
        writeLog(id, "reject", "验收驳回", OaTaskStatus.nameOf(before), reason, userId, userName);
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
        saveMember(id, executorId, executorName, "owner");
        writeLog(id, "assign", "指派负责人",
                before == null ? "未指派" : String.valueOf(before),
                executorId == null ? "未指派" : String.valueOf(executorId),
                userId, userName);
    }

    // ==================== 多视图 ====================

    @Override
    public List<OaTaskVO> getTaskListView(OaTaskQueryDTO query) {
        return loadAll(query).stream().map(TaskConverter::toVO).collect(Collectors.toList());
    }

    @Override
    public List<KanbanColumnVO> getKanbanView(OaTaskQueryDTO query) {
        List<CollabTaskPO> all = loadAll(query);
        int[] statuses = {OaTaskStatus.PENDING, OaTaskStatus.IN_PROGRESS, OaTaskStatus.ACCEPTING,
                OaTaskStatus.COMPLETED, OaTaskStatus.PAUSED, OaTaskStatus.CANCELLED};
        List<KanbanColumnVO> columns = new ArrayList<>();
        for (int s : statuses) {
            List<OaTaskVO> tasks = all.stream()
                    .filter(t -> Objects.equals(t.getStatus(), s))
                    .map(TaskConverter::toVO)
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
        po.setReadFlag(1);
        taskMapper.updateById(po);
        writeLog(id, "read", "标记已读", null, String.valueOf(userId), userId, "");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long copyTask(Long id, Long userId, String userName) {
        CollabTaskPO src = requireTask(id, "任务不存在: id=" + id);
        CollabTaskPO copy = new CollabTaskPO();
        copy.setTitle(src.getTitle() + "(副本)");
        copy.setDescription(src.getDescription());
        copy.setType(src.getType());
        copy.setCategory(src.getCategory());
        copy.setStatus(OaTaskStatus.PENDING);
        copy.setPriority(src.getPriority());
        copy.setProjectId(src.getProjectId());
        copy.setModuleId(src.getModuleId());
        copy.setPlanStart(src.getPlanStart());
        copy.setPlanEnd(src.getPlanEnd());
        copy.setDueDate(src.getDueDate());
        copy.setEstHours(src.getEstHours());
        copy.setWeight(src.getWeight());
        copy.setAcceptanceCriteria(src.getAcceptanceCriteria());
        copy.setTags(src.getTags());
        copy.setLevel(1);
        copy.setProgress(0);
        copy.setCreatorId(userId);
        copy.setOwnerId(userId);
        copy.setCreateBy(userId);
        copy.setUpdateBy(userId);
        copy.setCreateTime(LocalDateTime.now());
        copy.setUpdateTime(LocalDateTime.now());
        copy.setTaskNo(generateTaskNo());
        taskMapper.insert(copy);
        writeLog(copy.getId(), "copy", "复制任务", String.valueOf(id), copy.getTitle(), userId, userName);
        return copy.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void moveToProject(Long id, Long projectId, String projectName, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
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
        CollabTaskPO parent = requireTask(parentId, "父任务不存在: id=" + parentId);
        int childLevel = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
        if (childLevel > 5) {
            throw new ServiceException("子任务最多支持5层嵌套");
        }
        child.setParentId(parentId);
        child.setRootId(parent.getRootId() == null ? parent.getId() : parent.getRootId());
        child.setLevel(childLevel);
        child.setUpdateBy(userId);
        child.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(child);
        writeLog(id, "toChild", "转为子任务", String.valueOf(id), String.valueOf(parentId), userId, userName);
    }

    @Override
    public void upgradeToParentTask(Long id, Long userId, String userName) {
        CollabTaskPO po = requireTask(id, "任务不存在: id=" + id);
        po.setParentId(null);
        po.setRootId(null);
        po.setLevel(1);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(po);
        writeLog(id, "toParent", "升级为父任务", null, null, userId, userName);
    }

    // ==================== 协作者 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addTeamWorker(Long id, String userIds, Long userId, String userName) {
        requireTask(id, "任务不存在: id=" + id);
        for (Long uid : TaskConverter.toLongList(userIds)) {
            saveMember(id, uid, null, "teamworker");
        }
        writeLog(id, "teamworker", "添加协作者", null, userIds, userId, userName);
    }

    @Override
    public void deleteTeamWorker(Long id, Long workerId, String userName) {
        memberMapper.delete(new LambdaQueryWrapper<CollabTaskMemberPO>()
                .eq(CollabTaskMemberPO::getTaskId, id)
                .eq(CollabTaskMemberPO::getUserId, workerId));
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
        requireTask(id, "任务不存在: id=" + id);
        requireTask(predecessorId, "前驱任务不存在: id=" + predecessorId);
        if (Objects.equals(id, predecessorId)) {
            throw new ServiceException("不能依赖自身");
        }
        if (dependencyMapper.selectCount(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                .eq(CollabTaskDependencyPO::getTaskId, id)
                .eq(CollabTaskDependencyPO::getTargetTaskId, predecessorId)) > 0) {
            return;
        }
        CollabTaskDependencyPO dep = new CollabTaskDependencyPO();
        dep.setTaskId(id);
        dep.setTargetTaskId(predecessorId);
        dep.setDepType("FS");
        dependencyMapper.insert(dep);
    }

    @Override
    public void deletePredecessor(Long id, Long predecessorId) {
        dependencyMapper.delete(new LambdaQueryWrapper<CollabTaskDependencyPO>()
                .eq(CollabTaskDependencyPO::getTaskId, id)
                .eq(CollabTaskDependencyPO::getTargetTaskId, predecessorId));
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
        addPredecessor(successorId, id, userName);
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
        return taskMapper.selectBatchIds(taskIds).stream().map(TaskConverter::toVO).collect(Collectors.toList());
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
        }
    }

    @Override
    public void removeFavorite(Long id, Long userId) {
        favoriteMapper.delete(new LambdaQueryWrapper<CollabTaskFavoritePO>()
                .eq(CollabTaskFavoritePO::getTaskId, id)
                .eq(CollabTaskFavoritePO::getUserId, userId));
    }

    @Override
    public boolean isFavorite(Long id, Long userId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<CollabTaskFavoritePO>()
                .eq(CollabTaskFavoritePO::getTaskId, id)
                .eq(CollabTaskFavoritePO::getUserId, userId)) > 0;
    }

    // ==================== 内部工具 ====================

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
        String role = taskPermService.roleOf(userId);
        if (OaTaskPermService.ROLE_SYSTEM.equals(role) || OaTaskPermService.ROLE_LEADER.equals(role)) {
            return;
        }
        if (Objects.equals(po.getCreatorId(), userId)
                || Objects.equals(po.getCreateBy(), userId)
                || Objects.equals(po.getOwnerId(), userId)
                || inIdCsv(po.getParticipantIds(), userId)
                || memberMapper.selectCount(new LambdaQueryWrapper<CollabTaskMemberPO>()
                        .eq(CollabTaskMemberPO::getTaskId, po.getId())
                        .eq(CollabTaskMemberPO::getUserId, userId)) > 0) {
            return;
        }
        throw new ServiceException("无权操作该任务：仅任务创建人、负责人或成员可操作");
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
        qw.eq(query != null && query.ownerId() != null, CollabTaskPO::getOwnerId, query == null ? null : query.ownerId());
        qw.orderByAsc(CollabTaskPO::getSortOrder).orderByAsc(CollabTaskPO::getId);
        return taskMapper.selectList(qw);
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
        return "CT" + System.currentTimeMillis();
    }

    private boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /** 协作者条目（返回给前端） */
    public record WorkerItem(Long userId, String userName, String roleType) {
    }

    /** 依赖条目 */
    public record DependencyItem(Long id, Long taskId, String depType) {
        DependencyItem(CollabTaskDependencyPO d) {
            this(d.getId(), d.getTaskId(), d.getDepType());
        }
    }
}