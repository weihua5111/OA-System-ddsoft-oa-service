package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.ChecklistItem;
import org.flowengine.oaproject.task.domain.ct.repository.ChecklistItemRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtChecklistPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtChecklistMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_checklist 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class ChecklistItemRepositoryImpl implements ChecklistItemRepository {

    private final CtChecklistMapper mapper;

    @Override
    public Long save(ChecklistItem entity) {
        CtChecklistPO po = new CtChecklistPO();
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
    public ChecklistItem findById(Long id) {
        CtChecklistPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<ChecklistItem> findByIds(Collection<Long> ids) {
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
    public List<ChecklistItem> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtChecklistPO> w = new LambdaQueryWrapper<>();
        w.eq(CtChecklistPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtChecklistPO> w = new LambdaQueryWrapper<>();
        w.eq(CtChecklistPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    private ChecklistItem toDomain(CtChecklistPO po) {
        if (po == null) {
            return null;
        }
        ChecklistItem e = new ChecklistItem();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
