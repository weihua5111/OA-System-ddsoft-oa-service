package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.Recurrence;
import org.flowengine.oaproject.task.domain.ct.repository.RecurrenceRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtRecurrencePO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtRecurrenceMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：循环任务仓储实现（ct 重构 T0-07）
 */
@Repository
@RequiredArgsConstructor
public class RecurrenceRepositoryImpl implements RecurrenceRepository {

    private final CtRecurrenceMapper mapper;

    @Override
    public Long save(Recurrence recurrence) {
        CtRecurrencePO po = new CtRecurrencePO();
        BeanUtils.copyProperties(recurrence, po);
        if (recurrence.getId() == null) {
            mapper.insert(po);
            recurrence.setId(po.getId());
        } else {
            po.setUpdateTime(LocalDateTime.now());
            mapper.updateById(po);
        }
        return po.getId();
    }

    @Override
    public List<Recurrence> findDue(LocalDate date) {
        LambdaQueryWrapper<CtRecurrencePO> w = new LambdaQueryWrapper<>();
        w.eq(CtRecurrencePO::getEnabled, 1)
                .and(x -> x.isNull(CtRecurrencePO::getLastGenDate).or().lt(CtRecurrencePO::getLastGenDate, date))
                .and(x -> x.isNull(CtRecurrencePO::getEndDate).or().ge(CtRecurrencePO::getEndDate, date))
                .and(x -> x.isNull(CtRecurrencePO::getStartDate).or().le(CtRecurrencePO::getStartDate, date));
        return mapper.selectList(w).stream().map(this::toDomain).toList();
    }

    @Override
    public Recurrence findByTaskId(Long taskId) {
        LambdaQueryWrapper<CtRecurrencePO> w = new LambdaQueryWrapper<>();
        w.eq(CtRecurrencePO::getTaskId, taskId);
        return toDomain(mapper.selectOne(w));
    }

    private Recurrence toDomain(CtRecurrencePO po) {
        if (po == null) {
            return null;
        }
        Recurrence e = new Recurrence();
        BeanUtils.copyProperties(po, e);
        return e;
    }
}