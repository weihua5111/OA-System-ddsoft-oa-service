package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Collection;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.infrastructure.pm.mapper.*;
import org.flowengine.pm.domain.model.entity.PmRecycle;
import org.flowengine.infrastructure.pm.persistence.PmRecyclePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmRecycleConverter;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmRecycleRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_recycle 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRecycleRepositoryImpl implements PmRecycleRepository {

    private final PmRecycleMapper mapper;
    // 级联恢复/物理清理覆盖项目删除批次的全部子表（与 PmProjectApplicationService.delete 的 cascade_json 键一一对应）
    private final PmProjectMapper projectMapper;
    private final PmTaskMapper taskMapper;
    private final PmTaskUserMapper taskUserMapper;
    private final PmTaskDepMapper taskDepMapper;
    private final PmMemberMapper memberMapper;
    private final PmStageMapper stageMapper;
    private final PmMilestoneMapper milestoneMapper;
    private final PmIterationMapper iterationMapper;
    private final PmWorklogMapper worklogMapper;
    private final PmRiskMapper riskMapper;
    private final PmIssueMapper issueMapper;
    private final PmChangeMapper changeMapper;
    private final PmBudgetItemMapper budgetItemMapper;
    private final PmCostRecordMapper costRecordMapper;
    private final PmDocDirMapper docDirMapper;
    private final PmDocumentMapper documentMapper;
    private final PmDocVersionMapper docVersionMapper;
    private final PmCommentMapper commentMapper;
    private final PmAttachmentMapper attachmentMapper;
    private final PmViewConfigMapper viewConfigMapper;
    private final PmTagMapper tagMapper;
    private final PmRuleMapper ruleMapper;
    private final PmBaselineMapper baselineMapper;
    private final PmBaselineItemMapper baselineItemMapper;
    private final PmStakeholderMapper stakeholderMapper;
    private final PmNotificationMapper notificationMapper;
    private final PmActivityMapper activityMapper;
    private final PmDailySnapshotMapper dailySnapshotMapper;

    @Override
    public PmRecycle selectById(Long id) {
        LambdaQueryWrapper<PmRecyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRecyclePO::getId, id);
        return PmRecycleConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmRecycle> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRecyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRecyclePO::getId, ids);
        return PmRecycleConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmRecycle> selectPageByProjectScope(int pageNum, int pageSize, Long projectId, Collection<Long> scopeProjectIds) {
        LambdaQueryWrapper<PmRecyclePO> wrapper = new LambdaQueryWrapper<>();
        if (scopeProjectIds != null) {
            wrapper.in(PmRecyclePO::getProjectId, scopeProjectIds);
        }
        wrapper.eq(projectId != null, PmRecyclePO::getProjectId, projectId);
        wrapper.orderByDesc(PmRecyclePO::getDeletedAt);
        Page<PmRecyclePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmRecycleConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmRecycle> selectDeletedBefore(LocalDateTime cutoff) {
        LambdaQueryWrapper<PmRecyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.lt(PmRecyclePO::getDeletedAt, cutoff);
        return PmRecycleConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmRecycle entity) {
        PmRecyclePO po = PmRecycleConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmRecycle patch) {
        LambdaUpdateWrapper<PmRecyclePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmRecyclePO::getId, patch.getId());
        wrapper
               .set(patch.getProjectId() != null, PmRecyclePO::getProjectId, patch.getProjectId())
               .set(patch.getTargetType() != null, PmRecyclePO::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmRecyclePO::getTargetId, patch.getTargetId())
               .set(patch.getTargetName() != null, PmRecyclePO::getTargetName, patch.getTargetName())
               .set(patch.getCascadeJson() != null, PmRecyclePO::getCascadeJson, patch.getCascadeJson())
               .set(patch.getDeletedBy() != null, PmRecyclePO::getDeletedBy, patch.getDeletedBy())
               .set(patch.getDeletedName() != null, PmRecyclePO::getDeletedName, patch.getDeletedName())
               .set(patch.getDeletedAt() != null, PmRecyclePO::getDeletedAt, patch.getDeletedAt())
               .set(PmRecyclePO::getUpdateBy, patch.getUpdateBy())
               .set(PmRecyclePO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmRecycle> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmRecyclePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRecyclePO::getProjectId, projectId);
        return PmRecycleConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public int restoreRows(String table, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        if ("pm_task".equals(table)) {
            // 20261206-chenweihua：项目任务已统一存 collab_task，删除标记有两处——
            // pm_del_flag 是 PM 自己的，del_flag 是总表（整型，任务中心据此过滤），恢复必须一起清。
            UpdateWrapper<PmTask> taskWrapper = new UpdateWrapper<>();
            taskWrapper.in("id", ids)
                       .eq("pm_del_flag", "1")
                       .set("pm_del_flag", "0")
                       .set("del_flag", 0)
                       .set("update_time", LocalDateTime.now());
            return taskMapper.update(null, taskWrapper);
        }
        BaseMapper target = mapperOf(table);
        UpdateWrapper<Object> wrapper = new UpdateWrapper<>();
        wrapper.in("id", ids)
               .eq("del_flag", "1")
               .set("del_flag", "0")
               .set("update_time", LocalDateTime.now());
        return target.update(null, wrapper);
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public int purgeRows(String table, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        BaseMapper target = mapperOf(table);
        QueryWrapper<Object> wrapper = new QueryWrapper<>();
        wrapper.in("id", ids);
        return target.delete(wrapper);
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public int purgeByProject(String table, Long projectId) {
        if (projectId == null) {
            return 0;
        }
        BaseMapper target;
        if ("pm_activity".equals(table)) {
            // 审计表默认禁删（触发器兜底），物理清理前在事务内显式放开
            mapper.allowActivityPurge();
            target = activityMapper;
        } else if ("pm_daily_snapshot".equals(table)) {
            target = dailySnapshotMapper;
        } else {
            throw new ServiceException("未知流水表，拒绝操作：" + table);
        }
        QueryWrapper<Object> wrapper = new QueryWrapper<>();
        wrapper.eq("project_id", projectId);
        return target.delete(wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        QueryWrapper<PmRecyclePO> wrapper = new QueryWrapper<>();
        wrapper.in("id", ids);
        return mapper.delete(wrapper);
    }

    /** 表名白名单：cascade_json 的键只允许映射到已知 Mapper，杜绝任意表名注入 */
    private BaseMapper<?> mapperOf(String table) {
        return switch (table == null ? "" : table) {
            case "pm_project" -> projectMapper;
            case "pm_task" -> taskMapper;
            case "pm_task_user" -> taskUserMapper;
            case "pm_task_dep" -> taskDepMapper;
            case "pm_member" -> memberMapper;
            case "pm_stage" -> stageMapper;
            case "pm_milestone" -> milestoneMapper;
            case "pm_iteration" -> iterationMapper;
            case "pm_worklog" -> worklogMapper;
            case "pm_risk" -> riskMapper;
            case "pm_issue" -> issueMapper;
            case "pm_change" -> changeMapper;
            case "pm_budget_item" -> budgetItemMapper;
            case "pm_cost_record" -> costRecordMapper;
            case "pm_doc_dir" -> docDirMapper;
            case "pm_document" -> documentMapper;
            case "pm_doc_version" -> docVersionMapper;
            case "pm_comment" -> commentMapper;
            case "pm_attachment" -> attachmentMapper;
            case "pm_view_config" -> viewConfigMapper;
            case "pm_tag" -> tagMapper;
            case "pm_rule" -> ruleMapper;
            case "pm_baseline" -> baselineMapper;
            case "pm_baseline_item" -> baselineItemMapper;
            case "pm_stakeholder" -> stakeholderMapper;
            case "pm_notification" -> notificationMapper;
            default -> throw new ServiceException("未知级联表，拒绝操作：" + table);
        };
    }
}
