package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.TaskType;
import org.flowengine.oaproject.task.domain.ct.repository.TaskTypeRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtTypePO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtTypeMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_type 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class TaskTypeRepositoryImpl implements TaskTypeRepository {

    private final CtTypeMapper mapper;

    @Override
    public Long save(TaskType entity) {
        CtTypePO po = new CtTypePO();
        BeanUtils.copyProperties(entity, po);
        if (entity.getId() == null) {
            mapper.insert(po);
            entity.setId(po.getId());
        } else {
            po.setUpdateTime(java.time.LocalDateTime.now());
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public TaskType findById(Long id) {
        CtTypePO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<TaskType> findByIds(Collection<Long> ids) {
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
    public TaskType findByCode(String code) {
        LambdaQueryWrapper<CtTypePO> w = new LambdaQueryWrapper<>();
        w.eq(CtTypePO::getCode, code);
        return toDomain(mapper.selectOne(w));
    }

    private TaskType toDomain(CtTypePO po) {
        if (po == null) {
            return null;
        }
        TaskType e = new TaskType();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
