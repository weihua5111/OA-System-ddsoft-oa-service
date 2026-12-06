package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTaskMapper;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 项目任务仓储实现（20261206-chenweihua：表从 pm_task 换成 collab_task）。
 *
 * <p>项目任务与任务中心共用 collab_task 一行，因此这里有两类列要维护：
 * <ul>
 *   <li>PM 列：pm_* 扩展列 + 与总表同名同义的列；</li>
 *   <li>投影列：status/priority/plan_start/plan_end/est_hours/actual_hours/task_no/del_flag 等，
 *       由 PM 值派生写入，使任务中心的列表、看板、详情与项目页始终一致。</li>
 * </ul>
 * 20261206-chenweihua：项目页任务列表不再按 {@code source='PM'} 拆分，
 * 项目下全部任务（PM 新建的与任务中心/项目页新建的）同表展示，只过滤两处删除标记；
 * 任务中心新建的任务没有 pm_ 列，读出来时由 {@link #derive} 用总表列兜底展示。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTaskRepositoryImpl implements PmTaskRepository {

    private final PmTaskMapper mapper;
    /** 与全局 IdentifierGenerator 同一实例，保证主键策略与其它表一致 */
    private final IdentifierGenerator identifierGenerator;

    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";
    /** 项目任务在总表中的来源标记 */
    private static final String SOURCE_PM = "PM";
    /** 项目任务在总表中的关联业务类型 */
    private static final String BIZ_PROJECT = "project";

    /**
     * 项目任务查询基条件（20261206-chenweihua：不再按来源拆分）。
     *
     * <p>项目页任务列表现在展示项目下全部任务：PM 新建的任务（source=PM，pm_ 列完整）
     * 与任务中心/项目页新建的任务（source 为空，只有总表列）都在同一个列表里，
     * 只保留两处删除标记，避免已删除任务混入。
     */
    private void applyBaseFilter(LambdaQueryWrapper<PmTask> wrapper) {
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        wrapper.eq(PmTask::getCollabDelFlag, 0);
    }

    /**
     * 兜底补全展示字段：任务中心新建的任务没有 pm_ 扩展列，
     * 直接读出来会在项目任务表格里出现空白状态/优先级/计划日期/编号。
     * 这里只补 null 值（PM 原值优先），且只影响返回对象，不回写数据库。
     */
    private PmTask derive(PmTask t) {
        if (t == null) {
            return null;
        }
        if (t.getStatus() == null) {
            t.setStatus(statusKey(t.getCollabStatus()));
        }
        if (t.getStatusCategory() == null) {
            t.setStatusCategory(statusCategory(t.getCollabStatus()));
        }
        if (t.getPriority() == null) {
            t.setPriority(priorityKey(t.getCollabPriority()));
        }
        if (t.getPlannedStart() == null && t.getCollabPlanStart() != null) {
            t.setPlannedStart(t.getCollabPlanStart().toLocalDate());
        }
        if (t.getPlannedEnd() == null && t.getCollabPlanEnd() != null) {
            t.setPlannedEnd(t.getCollabPlanEnd().toLocalDate());
        }
        if (t.getEstimatedHours() == null && t.getCollabEstHours() != null) {
            t.setEstimatedHours(BigDecimal.valueOf(t.getCollabEstHours()));
        }
        if (t.getConsumedHours() == null && t.getCollabActualHours() != null) {
            t.setConsumedHours(BigDecimal.valueOf(t.getCollabActualHours()));
        }
        if (t.getItemType() == null) {
            t.setItemType(t.getCollabType());
        }
        if (t.getTaskCode() == null) {
            t.setTaskCode(t.getCollabTaskNo());
        }
        if (t.getDelFlag() == null) {
            t.setDelFlag(NOT_DELETED);
        }
        return t;
    }

    private List<PmTask> deriveAll(List<PmTask> list) {
        if (list != null) {
            list.forEach(this::derive);
        }
        return list;
    }

    @Override
    public PmTask selectById(Long id) {
        LambdaQueryWrapper<PmTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTask::getId, id);
        applyBaseFilter(wrapper);
        return derive(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmTask> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTask::getId, ids);
        applyBaseFilter(wrapper);
        return deriveAll(mapper.selectList(wrapper));
    }

    @Override
    public List<PmTask> selectList(LambdaQueryWrapper<PmTask> wrapper) {
        applyBaseFilter(wrapper);
        return deriveAll(mapper.selectList(wrapper));
    }

    @Override
    public IPage<PmTask> selectPage(IPage<PmTask> page, LambdaQueryWrapper<PmTask> wrapper) {
        applyBaseFilter(wrapper);
        IPage<PmTask> result = mapper.selectPage(page, wrapper);
        deriveAll(result.getRecords());
        return result;
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmTask> wrapper) {
        applyBaseFilter(wrapper);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmTask entity) {
        // 先定主键：source_id 要与 id 一致，必须在 insert 之前拿到 id（MP 是在 SQL 执行时才回填的）
        if (entity.getId() == null) {
            entity.setId(identifierGenerator.nextId(entity).longValue());
        }
        // 首写补齐总表投影与来源标记，保证任务中心立即可见这一条项目任务
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        entity.setCollabSource(SOURCE_PM);
        entity.setCollabSourceId(entity.getId());
        entity.setCollabBizType(BIZ_PROJECT);
        entity.setCollabBizId(entity.getProjectId());
        entity.setCollabCategory(SOURCE_PM);
        entity.setCollabType(entity.getItemType());
        entity.setCollabTaskNo(entity.getTaskCode());
        entity.setCollabSourceStatus(entity.getStatus());
        entity.setCollabStatus(statusCode(entity.getStatusCategory(), entity.getStatus()));
        entity.setCollabPriority(priorityCode(entity.getPriority()));
        entity.setCollabPlanStart(atStartOfDay(entity.getPlannedStart()));
        entity.setCollabPlanEnd(atStartOfDay(entity.getPlannedEnd()));
        entity.setCollabDueDate(atStartOfDay(entity.getPlannedEnd()));
        entity.setCollabEstHours(toHours(entity.getEstimatedHours()));
        entity.setCollabActualHours(toHours(entity.getConsumedHours()));
        entity.setCollabDelFlag(0);
        return mapper.insert(entity);
    }

    @Override
    public int updateWithVersion(PmTask patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTask::getId, patch.getId());
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmTask::getVersion, expectedVersion);
        }
        applyPmColumns(wrapper, patch);
        applyMirrorColumns(wrapper, patch);
        wrapper.set(PmTask::getUpdateBy, patch.getUpdateBy())
               .set(PmTask::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int updatePmOnly(PmTask patch) {
        LambdaUpdateWrapper<PmTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTask::getId, patch.getId());
        wrapper.eq(PmTask::getDelFlag, NOT_DELETED);
        // 只写 PM 列（含与总表共用的 title/description/progress/actual_end，值相同重复写无副作用）
        // 注意：这里不能再额外 set 同一列，PostgreSQL 会报 multiple assignments to same column
        applyPmColumns(wrapper, patch);
        wrapper.set(PmTask::getUpdateBy, patch.getUpdateBy())
               .set(PmTask::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    /** PM 列写入（patch 只写非 null 字段） */
    private void applyPmColumns(LambdaUpdateWrapper<PmTask> wrapper, PmTask patch) {
        wrapper
               .set(patch.getProjectId() != null, PmTask::getProjectId, patch.getProjectId())
               .set(patch.getTaskNo() != null, PmTask::getTaskNo, patch.getTaskNo())
               .set(patch.getTaskCode() != null, PmTask::getTaskCode, patch.getTaskCode())
               .set(patch.getTitle() != null, PmTask::getTitle, patch.getTitle())
               .set(patch.getItemType() != null, PmTask::getItemType, patch.getItemType())
               .set(patch.getParentId() != null, PmTask::getParentId, patch.getParentId())
               .set(patch.getPath() != null, PmTask::getPath, patch.getPath())
               .set(patch.getLevel() != null, PmTask::getLevel, patch.getLevel())
               .set(patch.getSortNo() != null, PmTask::getSortNo, patch.getSortNo())
               .set(patch.getRank() != null, PmTask::getRank, patch.getRank())
               .set(patch.getStatus() != null, PmTask::getStatus, patch.getStatus())
               .set(patch.getStatusCategory() != null, PmTask::getStatusCategory, patch.getStatusCategory())
               .set(patch.getPriority() != null, PmTask::getPriority, patch.getPriority())
               .set(patch.getAssigneeId() != null, PmTask::getAssigneeId, patch.getAssigneeId())
               .set(patch.getAssigneeName() != null, PmTask::getAssigneeName, patch.getAssigneeName())
               .set(patch.getCreatorId() != null, PmTask::getCreatorId, patch.getCreatorId())
               .set(patch.getCreatorName() != null, PmTask::getCreatorName, patch.getCreatorName())
               .set(patch.getPlannedStart() != null, PmTask::getPlannedStart, patch.getPlannedStart())
               .set(patch.getPlannedEnd() != null, PmTask::getPlannedEnd, patch.getPlannedEnd())
               .set(patch.getBaselineStart() != null, PmTask::getBaselineStart, patch.getBaselineStart())
               .set(patch.getBaselineEnd() != null, PmTask::getBaselineEnd, patch.getBaselineEnd())
               .set(patch.getActualStart() != null, PmTask::getActualStart, patch.getActualStart())
               .set(patch.getActualEnd() != null, PmTask::getActualEnd, patch.getActualEnd())
               .set(patch.getEstimatedHours() != null, PmTask::getEstimatedHours, patch.getEstimatedHours())
               .set(patch.getRemainingHours() != null, PmTask::getRemainingHours, patch.getRemainingHours())
               .set(patch.getConsumedHours() != null, PmTask::getConsumedHours, patch.getConsumedHours())
               .set(patch.getStoryPoints() != null, PmTask::getStoryPoints, patch.getStoryPoints())
               .set(patch.getDurationDays() != null, PmTask::getDurationDays, patch.getDurationDays())
               .set(patch.getProgress() != null, PmTask::getProgress, patch.getProgress())
               .set(patch.getIsMilestone() != null, PmTask::getIsMilestone, patch.getIsMilestone())
               .set(patch.getIterationId() != null, PmTask::getIterationId, patch.getIterationId())
               .set(patch.getConstraintType() != null, PmTask::getConstraintType, patch.getConstraintType())
               .set(patch.getConstraintDate() != null, PmTask::getConstraintDate, patch.getConstraintDate())
               .set(patch.getTotalFloat() != null, PmTask::getTotalFloat, patch.getTotalFloat())
               .set(patch.getSecurityRole() != null, PmTask::getSecurityRole, patch.getSecurityRole())
               .set(patch.getExtraJson() != null, PmTask::getExtraJson, patch.getExtraJson())
               .set(patch.getTags() != null, PmTask::getTags, patch.getTags())
               .set(patch.getChangeFreeze() != null, PmTask::getChangeFreeze, patch.getChangeFreeze())
               .set(patch.getExternalId() != null, PmTask::getExternalId, patch.getExternalId())
               .set(patch.getDescription() != null, PmTask::getDescription, patch.getDescription());
    }

    /** 总表投影列写入：只有 PM 侧真正改了对应字段才重算，避免把任务中心写的值冲掉 */
    private void applyMirrorColumns(LambdaUpdateWrapper<PmTask> wrapper, PmTask patch) {
        if (patch.getStatus() != null || patch.getStatusCategory() != null) {
            Integer code = statusCode(patch.getStatusCategory(), patch.getStatus());
            wrapper.set(true, PmTask::getCollabStatus, code);
            wrapper.set(patch.getStatus() != null, PmTask::getCollabSourceStatus, patch.getStatus());
        }
        if (patch.getPriority() != null) {
            wrapper.set(true, PmTask::getCollabPriority, priorityCode(patch.getPriority()));
        }
        if (patch.getPlannedStart() != null) {
            wrapper.set(true, PmTask::getCollabPlanStart, atStartOfDay(patch.getPlannedStart()));
        }
        if (patch.getPlannedEnd() != null) {
            LocalDateTime end = atStartOfDay(patch.getPlannedEnd());
            wrapper.set(true, PmTask::getCollabPlanEnd, end);
            wrapper.set(true, PmTask::getCollabDueDate, end);
        }
        if (patch.getEstimatedHours() != null) {
            wrapper.set(true, PmTask::getCollabEstHours, toHours(patch.getEstimatedHours()));
        }
        if (patch.getConsumedHours() != null) {
            wrapper.set(true, PmTask::getCollabActualHours, toHours(patch.getConsumedHours()));
        }
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTask::getId, ids)
               .eq(PmTask::getDelFlag, NOT_DELETED)
               .set(PmTask::getDelFlag, DELETED)
               // 总表同步置删，任务中心不再展示这条项目任务
               .set(PmTask::getCollabDelFlag, 1)
               .set(PmTask::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int reassignIteration(List<Long> taskIds, Long iterationId, String updateBy) {
        if (taskIds == null || taskIds.isEmpty()) {
            return 0;
        }
        // 迭代关闭批量迁移：iterationId 为 null 时显式 SET NULL 回待办，version+1 让并发编辑者感知冲突
        LambdaUpdateWrapper<PmTask> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTask::getId, taskIds)
               .eq(PmTask::getDelFlag, NOT_DELETED)
               .set(PmTask::getIterationId, iterationId)
               .set(PmTask::getUpdateBy, updateBy)
               .set(PmTask::getUpdateTime, LocalDateTime.now())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmTask> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmTask> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTask::getProjectId, projectId);
        applyBaseFilter(wrapper);
        return mapper.selectList(wrapper);
    }

    // ===================== 值映射 =====================

    /** PM 状态类别/状态 key → 总表九态：todo→2待开始，doing→3进行中，done→6已完成，closed→8已取消 */
    private static Integer statusCode(String category, String statusKey) {
        if (category != null) {
            return switch (category) {
                case "doing" -> 3;
                case "done" -> 6;
                case "closed" -> 8;
                default -> 2;
            };
        }
        if (statusKey != null) {
            return switch (statusKey.toLowerCase(Locale.ROOT)) {
                case "doing", "in_progress", "in-progress" -> 3;
                case "done", "completed", "finished" -> 6;
                case "closed", "cancelled", "canceled" -> 8;
                default -> 2;
            };
        }
        return 2;
    }

    /** PM 优先级 P0-P3 → 总表 1低/2中/3高/4紧急 */
    private static Integer priorityCode(String priority) {
        if (priority == null) {
            return 2;
        }
        return switch (priority.toUpperCase(Locale.ROOT)) {
            case "P0" -> 4;
            case "P1" -> 3;
            case "P3" -> 1;
            default -> 2;
        };
    }

    /** 总表九态 → PM 状态 key（与 statusCode 互逆）：任务中心新建的任务没有 pm_status 时兜底展示 */
    private static String statusKey(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 3, 4, 5 -> "doing";
            case 6 -> "done";
            case 8, 9 -> "closed";
            default -> "todo";
        };
    }

    /** 总表九态 → PM 状态类别 todo/doing/done/closed（任务中心新建的任务兜底，跨类型报表口径一致） */
    private static String statusCategory(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 3, 4, 5 -> "doing";
            case 6 -> "done";
            case 8, 9 -> "closed";
            default -> "todo";
        };
    }

    /** 总表 1低/2中/3高/4紧急 → PM P0-P3（与 priorityCode 互逆） */
    private static String priorityKey(Integer priority) {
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

    private static LocalDateTime atStartOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    /** 工时：PM 用 numeric(8,2)，总表是整型列，四舍五入后投影 */
    private static Integer toHours(BigDecimal hours) {
        return hours == null ? null : hours.setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
