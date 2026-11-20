package org.flowengine.oaproject.task.infrastructure.ct.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.model.MetricDaily;
import org.flowengine.oaproject.task.domain.ct.repository.MetricDailyRepository;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtMetricDailyPO;
import org.flowengine.oaproject.task.infrastructure.ct.mapper.CtMetricDailyMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

/**
 * 20261116-chenweihua：度量快照仓储实现（ct 重构 T0-07）
 * upsert 幂等：同 stat_date+set_id 重复执行只更新不重复插入。
 */
@Repository
@RequiredArgsConstructor
public class MetricDailyRepositoryImpl implements MetricDailyRepository {

    private final CtMetricDailyMapper mapper;

    @Override
    public void upsert(MetricDaily snapshot) {
        CtMetricDailyPO existing = select(snapshot.getStatDate(), snapshot.getSetId());
        CtMetricDailyPO po = new CtMetricDailyPO();
        BeanUtils.copyProperties(snapshot, po);
        if (existing == null) {
            mapper.insert(po);
        } else {
            po.setId(existing.getId());
            mapper.updateById(po);
        }
    }

    @Override
    public MetricDaily find(LocalDate statDate, Long setId) {
        CtMetricDailyPO po = select(statDate, setId);
        if (po == null) {
            return null;
        }
        MetricDaily e = new MetricDaily();
        BeanUtils.copyProperties(po, e);
        return e;
    }

    private CtMetricDailyPO select(LocalDate statDate, Long setId) {
        LambdaQueryWrapper<CtMetricDailyPO> w = new LambdaQueryWrapper<>();
        w.eq(CtMetricDailyPO::getStatDate, statDate).eq(CtMetricDailyPO::getSetId, setId);
        return mapper.selectOne(w);
    }
}