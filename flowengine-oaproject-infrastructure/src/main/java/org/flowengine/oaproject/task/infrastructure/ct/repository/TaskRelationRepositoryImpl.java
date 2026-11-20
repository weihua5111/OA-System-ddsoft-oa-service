package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskRelation;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRelationRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtRelationPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtRelationMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_relation 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class TaskRelationRepositoryImpl implements TaskRelationRepository {

    private final CtRelationMapper mapper;

    @Override
    public Long save(TaskRelation entity) {
        CtRelationPO po = new CtRelationPO();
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
    public TaskRelation findById(Long id) {
        CtRelationPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<TaskRelation> findByIds(Collection<Long> ids) {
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
    public List<TaskRelation> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtRelationPO> w = new LambdaQueryWrapper<>();
        w.eq(CtRelationPO::getSourceTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtRelationPO> w = new LambdaQueryWrapper<>();
        w.eq(CtRelationPO::getSourceTaskId, taskId);
        return mapper.delete(w);
    }

    private TaskRelation toDomain(CtRelationPO po) {
        if (po == null) {
            return null;
        }
        TaskRelation e = new TaskRelation();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
