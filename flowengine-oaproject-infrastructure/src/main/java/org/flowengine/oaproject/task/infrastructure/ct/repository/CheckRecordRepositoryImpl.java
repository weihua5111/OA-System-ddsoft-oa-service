package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.CheckRecord;
import org.flowengine.oaproject.task.domain.ct.repository.CheckRecordRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtCheckRecordPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtCheckRecordMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * ct_check_record 仓储实现（ct 重构 T0-02）
 * 无 del_flag 列，删除为物理删除（关联/流水类数据）。
 */
@Repository
@RequiredArgsConstructor
public class CheckRecordRepositoryImpl implements CheckRecordRepository {

    private final CtCheckRecordMapper mapper;

    @Override
    public Long save(CheckRecord entity) {
        CtCheckRecordPO po = new CtCheckRecordPO();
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
    public CheckRecord findById(Long id) {
        CtCheckRecordPO po = mapper.selectById(id);
        return toDomain(po);
    }

    @Override
    public List<CheckRecord> findByIds(Collection<Long> ids) {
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
    public List<CheckRecord> findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtCheckRecordPO> w = new LambdaQueryWrapper<>();
        w.eq(CtCheckRecordPO::getTaskId, taskId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public int deleteByTaskId(Long taskId) {
        LambdaQueryWrapper<CtCheckRecordPO> w = new LambdaQueryWrapper<>();
        w.eq(CtCheckRecordPO::getTaskId, taskId);
        return mapper.delete(w);
    }

    @Override
    public List<CheckRecord> findByItemId(Long checkItemId) {
        LambdaQueryWrapper<CtCheckRecordPO> w = new LambdaQueryWrapper<>();
        w.eq(CtCheckRecordPO::getCheckItemId, checkItemId);
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    private CheckRecord toDomain(CtCheckRecordPO po) {
        if (po == null) {
            return null;
        }
        CheckRecord e = new CheckRecord();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}
