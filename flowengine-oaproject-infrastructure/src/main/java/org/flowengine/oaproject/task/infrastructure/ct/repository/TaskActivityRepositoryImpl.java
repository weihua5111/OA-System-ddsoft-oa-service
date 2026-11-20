package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskActivity;
import org.flowengine.oaproject.task.domain.ct.repository.TaskActivityRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtActivityPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtActivityMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_activity 仓储实现（ct 重构 T0-02）
 * 无 del_flag 列，删除为物理删除（关联/流水类数据）。
 */
@Repository
@RequiredArgsConstructor
public class TaskActivityRepositoryImpl implements TaskActivityRepository {

    private final CtActivityMapper mapper;

    @Override
    public Long save(TaskActivity entity) {
        CtActivityPO po = new CtActivityPO();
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
    public TaskActivity findById(Long id) {
        CtActivityPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<TaskActivity> findByIds(Collection<Long> ids) {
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
    public List<TaskActivity> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtActivityPO> w = new LambdaQueryWrapper<>();
        w.eq(CtActivityPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtActivityPO> w = new LambdaQueryWrapper<>();
        w.eq(CtActivityPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    private TaskActivity toDomain(CtActivityPO po) {
        if (po == null) {
            return null;
        }
        TaskActivity e = new TaskActivity();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
