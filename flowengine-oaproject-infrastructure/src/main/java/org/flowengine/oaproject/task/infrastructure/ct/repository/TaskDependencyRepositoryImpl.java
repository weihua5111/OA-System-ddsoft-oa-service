package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskDependency;
import org.flowengine.oaproject.task.domain.ct.repository.TaskDependencyRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtDependencyPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtDependencyMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_dependency 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class TaskDependencyRepositoryImpl implements TaskDependencyRepository {

    private final CtDependencyMapper mapper;

    @Override
    public Long save(TaskDependency entity) {
        CtDependencyPO po = new CtDependencyPO();
        BeanUtils.copyProperties(entity, po);
        if (entity.getId() == null) {
            mapper.insert(po);
            entity.setId(po.getId());
        } else {
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public TaskDependency findById(Long id) {
        CtDependencyPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<TaskDependency> findByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectByIds(ids).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        return mapper.deleteByIds(ids);
    }

    @Override
    public List<TaskDependency> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtDependencyPO> w = new LambdaQueryWrapper<>();
        w.eq(CtDependencyPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtDependencyPO> w = new LambdaQueryWrapper<>();
        w.eq(CtDependencyPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    @Override
    public List<TaskDependency> findByTargetId(Long targetTaskId) {
        LambdaQueryWrapper<CtDependencyPO> w = new LambdaQueryWrapper<>();
        w.eq(CtDependencyPO::getTargetTaskId, targetTaskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public List<TaskDependency> findByTaskIds(java.util.Collection<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<CtDependencyPO> w = new LambdaQueryWrapper<>();
        w.in(CtDependencyPO::getTaskId, taskIds);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    private TaskDependency toDomain(CtDependencyPO po) {
        if (po == null) {
            return null;
        }
        TaskDependency e = new TaskDependency();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
