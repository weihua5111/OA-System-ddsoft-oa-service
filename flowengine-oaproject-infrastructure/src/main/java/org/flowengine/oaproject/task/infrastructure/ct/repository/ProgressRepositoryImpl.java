package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.Progress;
import org.flowengine.oaproject.task.domain.ct.repository.ProgressRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtProgressPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtProgressMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_progress 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class ProgressRepositoryImpl implements ProgressRepository {

    private final CtProgressMapper mapper;

    @Override
    public Long save(Progress entity) {
        CtProgressPO po = new CtProgressPO();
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
    public Progress findById(Long id) {
        CtProgressPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<Progress> findByIds(Collection<Long> ids) {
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
    public List<Progress> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtProgressPO> w = new LambdaQueryWrapper<>();
        w.eq(CtProgressPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtProgressPO> w = new LambdaQueryWrapper<>();
        w.eq(CtProgressPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    @Override
    public List<Progress> findByAuthorAndWorkDate(Long authorId, java.time.LocalDate workDate) {
        LambdaQueryWrapper<CtProgressPO> w = new LambdaQueryWrapper<>();
        w.eq(CtProgressPO::getAuthorId, authorId).eq(CtProgressPO::getWorkDate, workDate);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public long countUnreviewed(Long taskId) {
        LambdaQueryWrapper<CtProgressPO> w = new LambdaQueryWrapper<>();
        w.eq(CtProgressPO::getTaskId, taskId).eq(CtProgressPO::getReviewStatus, 0);
        return mapper.selectCount(w);
    }

    private Progress toDomain(CtProgressPO po) {
        if (po == null) {
            return null;
        }
        Progress e = new Progress();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
