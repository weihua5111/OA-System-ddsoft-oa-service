package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndMonthSeries;
import org.flowengine.indicator.domain.repository.IndSeriesRepository;
import org.flowengine.indicator.infrastructure.mapper.IndSeriesValueMapper;
import org.flowengine.indicator.infrastructure.persistence.IndSeriesValuePO;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 月度序列仓储实现。取每指标最大 stat_year 的 HQ 口径，装配 12 槽序列：
 * ty 未出数为 null（保留槽位，趋势图自然断点），ly/plan 缺行兜底 0。
 * 批量一次取回再分组，禁止逐指标 N+1。
 */
@RequiredArgsConstructor
@Repository
public class IndSeriesRepositoryImpl implements IndSeriesRepository {

    private final IndSeriesValueMapper mapper;

    private static final String HQ_ORG = "HQ";

    @Override
    public IndMonthSeries findLatest(String indicatorId) {
        return findLatestByIndicatorIds(List.of(indicatorId)).get(indicatorId);
    }

    @Override
    public void savePlan(String indicatorId, List<Double> plan) {
        List<IndSeriesValuePO> rows = mapper.selectList(new LambdaQueryWrapper<IndSeriesValuePO>()
            .eq(IndSeriesValuePO::getIndicatorId, indicatorId)
            .eq(IndSeriesValuePO::getOrgId, HQ_ORG));
        // 无序列的新指标按当前年度落计划行；已有序列沿用最大年度（与读侧 findLatest 同口径）
        int year = rows.stream().mapToInt(IndSeriesValuePO::getStatYear).max()
            .orElse(java.time.LocalDate.now().getYear());
        Map<Integer, IndSeriesValuePO> byMonth = new HashMap<>();
        for (IndSeriesValuePO po : rows) {
            if (po.getStatYear() == year) {
                byMonth.put(po.getMonthNo(), po);
            }
        }
        for (int m = 1; m <= 12; m += 1) {
            BigDecimal value = BigDecimal.valueOf(plan.get(m - 1));
            IndSeriesValuePO existing = byMonth.get(m);
            if (existing != null) {
                IndSeriesValuePO patch = new IndSeriesValuePO();
                patch.setId(existing.getId());
                patch.setPlanValue(value);
                patch.setUpdateTime(java.time.LocalDateTime.now());
                mapper.updateById(patch);
            } else {
                IndSeriesValuePO po = new IndSeriesValuePO();
                po.setIndicatorId(indicatorId);
                po.setOrgId(HQ_ORG);
                po.setStatYear(year);
                po.setMonthNo(m);
                po.setPlanValue(value);
                po.setTenantId(IndWriteSupport.tenantId());
                po.setCreateTime(java.time.LocalDateTime.now());
                po.setUpdateTime(java.time.LocalDateTime.now());
                mapper.insert(po);
            }
        }
    }

    @Override
    public Map<String, IndMonthSeries> findLatestByIndicatorIds(Collection<String> indicatorIds) {
        Map<String, IndMonthSeries> result = new HashMap<>();
        if (indicatorIds == null || indicatorIds.isEmpty()) {
            return result;
        }
        LambdaQueryWrapper<IndSeriesValuePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(IndSeriesValuePO::getIndicatorId, indicatorIds)
            .eq(IndSeriesValuePO::getOrgId, HQ_ORG);
        Map<String, List<IndSeriesValuePO>> byIndicator = new HashMap<>();
        for (IndSeriesValuePO po : mapper.selectList(wrapper)) {
            byIndicator.computeIfAbsent(po.getIndicatorId(), k -> new ArrayList<>()).add(po);
        }
        byIndicator.forEach((indicatorId, rows) -> result.put(indicatorId, assemble(rows)));
        return result;
    }

    /** 取最大年度，装配 12 槽 */
    private IndMonthSeries assemble(List<IndSeriesValuePO> rows) {
        int maxYear = rows.stream().mapToInt(IndSeriesValuePO::getStatYear).max().orElse(0);
        Map<Integer, IndSeriesValuePO> byMonth = new HashMap<>();
        for (IndSeriesValuePO po : rows) {
            if (po.getStatYear() == maxYear) {
                byMonth.put(po.getMonthNo(), po);
            }
        }
        List<Double> lastYear = new ArrayList<>(12);
        List<Double> thisYear = new ArrayList<>(12);
        List<Double> plan = new ArrayList<>(12);
        for (int m = 1; m <= 12; m += 1) {
            IndSeriesValuePO po = byMonth.get(m);
            thisYear.add(po != null ? toDouble(po.getTyValue()) : null);
            Double ly = po != null ? toDouble(po.getLyValue()) : null;
            Double pl = po != null ? toDouble(po.getPlanValue()) : null;
            lastYear.add(ly != null ? ly : 0);
            plan.add(pl != null ? pl : 0);
        }
        IndMonthSeries series = new IndMonthSeries();
        series.setLastYear(lastYear);
        series.setThisYear(thisYear);
        series.setPlan(plan);
        return series;
    }

    private static Double toDouble(BigDecimal value) {
        return value != null ? value.doubleValue() : null;
    }
}