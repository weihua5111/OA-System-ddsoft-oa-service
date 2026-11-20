package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.Worklog;
import org.flowengine.oaproject.task.domain.ct.repository.WorklogRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtWorklogPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtWorklogMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_worklog 仓储实现（ct 重构 T0-02）
 * 逻辑删除由 PO @TableLogic 承载，查询自动过滤。
 */
@Repository
@RequiredArgsConstructor
public class WorklogRepositoryImpl implements WorklogRepository {

    private final CtWorklogMapper mapper;

    @Override
    public Long save(Worklog entity) {
        CtWorklogPO po = new CtWorklogPO();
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
    public Worklog findById(Long id) {
        CtWorklogPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<Worklog> findByIds(Collection<Long> ids) {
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
    public List<Worklog> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtWorklogPO> w = new LambdaQueryWrapper<>();
        w.eq(CtWorklogPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtWorklogPO> w = new LambdaQueryWrapper<>();
        w.eq(CtWorklogPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    @Override
    public java.math.BigDecimal sumApprovedHours(Long taskId) {
        LambdaQueryWrapper<CtWorklogPO> w = new LambdaQueryWrapper<>();
        w.eq(CtWorklogPO::getTaskId, taskId).eq(CtWorklogPO::getStatus, 1);
        List<CtWorklogPO> rows = mapper.selectList(w);
        return rows.stream().map(CtWorklogPO::getHours)
                .filter(java.util.Objects::nonNull)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
    }

    @Override
    public List<Worklog> findByUserAndWorkDateBetween(Long userId, java.time.LocalDate from, java.time.LocalDate to) {
        LambdaQueryWrapper<CtWorklogPO> w = new LambdaQueryWrapper<>();
        w.eq(CtWorklogPO::getUserId, userId)
                .ge(CtWorklogPO::getWorkDate, from)
                .le(CtWorklogPO::getWorkDate, to);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Worklog> findByWorkDate(java.time.LocalDate workDate) {
        LambdaQueryWrapper<CtWorklogPO> w = new LambdaQueryWrapper<>();
        w.eq(CtWorklogPO::getWorkDate, workDate).last("limit 200");
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    private Worklog toDomain(CtWorklogPO po) {
        if (po == null) {
            return null;
        }
        Worklog e = new Worklog();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
