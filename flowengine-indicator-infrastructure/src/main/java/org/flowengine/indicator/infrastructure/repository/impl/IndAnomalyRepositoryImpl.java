package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndAnomalyAlertRef;
import org.flowengine.indicator.domain.model.IndAnomalySourceRow;
import org.flowengine.indicator.domain.repository.IndAnomalyRepository;
import org.flowengine.indicator.infrastructure.mapper.IndAlertResultMapper;
import org.flowengine.indicator.infrastructure.mapper.IndSeriesValueMapper;
import org.flowengine.indicator.infrastructure.persistence.IndAlertResultPO;
import org.flowengine.indicator.infrastructure.persistence.IndSeriesValuePO;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 异常检测来源仓储实现。
 * 租户隔离口径与相邻仓储一致：全部走 MyBatis-Plus BaseMapper + LambdaQueryWrapper，
 * 由 PlusTenantLineHandler 自动注入 tenant_id 谓词，不写裸 SQL（规范 §5.7）。
 */
@RequiredArgsConstructor
@Repository
public class IndAnomalyRepositoryImpl implements IndAnomalyRepository {

    private final IndSeriesValueMapper seriesValueMapper;
    private final IndAlertResultMapper alertResultMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<IndAnomalySourceRow> findSeriesRows(Collection<String> indicatorIds, int statYear) {
        if (indicatorIds == null || indicatorIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<IndSeriesValuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(IndSeriesValuePO::getIndicatorId, indicatorIds)
            .eq(IndSeriesValuePO::getStatYear, statYear);
        List<IndAnomalySourceRow> rows = new ArrayList<>();
        for (IndSeriesValuePO po : seriesValueMapper.selectList(wrapper)) {
            IndAnomalySourceRow row = new IndAnomalySourceRow();
            row.setId(po.getId());
            row.setIndicatorId(po.getIndicatorId());
            row.setOrgId(po.getOrgId());
            row.setStatYear(po.getStatYear());
            row.setMonthNo(po.getMonthNo());
            row.setTyValue(toDouble(po.getTyValue()));
            row.setLyValue(toDouble(po.getLyValue()));
            row.setPlanValue(toDouble(po.getPlanValue()));
            row.setTenantId(po.getTenantId());
            rows.add(row);
        }
        return rows;
    }

    @Override
    public int maxStatYear() {
        LambdaQueryWrapper<IndSeriesValuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(IndSeriesValuePO::getStatYear)
            .orderByDesc(IndSeriesValuePO::getStatYear)
            .last("LIMIT 1");
        List<IndSeriesValuePO> rows = seriesValueMapper.selectList(wrapper);
        return rows.isEmpty() || rows.get(0).getStatYear() == null
            ? LocalDate.now().getYear() : rows.get(0).getStatYear();
    }

    @Override
    public List<IndAnomalyAlertRef> findAlertResults(Collection<String> indicatorIds, int statYear) {
        if (indicatorIds == null || indicatorIds.isEmpty()) {
            return List.of();
        }
        String prefix = statYear + "-";
        LambdaQueryWrapper<IndAlertResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(IndAlertResultPO::getIndicatorId, indicatorIds)
            .likeRight(IndAlertResultPO::getCycle, prefix)
            .eq(IndAlertResultPO::getDelFlag, NOT_DELETED);
        List<IndAnomalyAlertRef> rows = new ArrayList<>();
        for (IndAlertResultPO po : alertResultMapper.selectList(wrapper)) {
            IndAnomalyAlertRef ref = new IndAnomalyAlertRef();
            ref.setId(po.getId());
            ref.setIndicatorId(po.getIndicatorId());
            ref.setIndicatorName(po.getIndicatorName());
            ref.setUnitId(po.getUnitId());
            ref.setUnitName(po.getUnitName());
            ref.setCycle(po.getCycle());
            ref.setValue(toDouble(po.getValue()));
            ref.setTarget(toDouble(po.getTarget()));
            ref.setDev(toDouble(po.getDev()));
            ref.setLevel(po.getLevel());
            ref.setStreak(po.getStreak());
            ref.setRuleId(po.getRuleId());
            ref.setRunbook(po.getRunbook());
            ref.setTenantId(po.getTenantId());
            rows.add(ref);
        }
        return rows;
    }

    private static Double toDouble(BigDecimal value) {
        return value != null ? value.doubleValue() : null;
    }
}
