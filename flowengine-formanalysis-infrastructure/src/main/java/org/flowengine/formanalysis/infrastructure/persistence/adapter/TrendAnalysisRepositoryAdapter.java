package org.flowengine.formanalysis.infrastructure.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.formanalysis.domain.model.aggregate.TrendAnalysis;
import org.flowengine.formanalysis.domain.repository.TrendAnalysisRepository;
import org.flowengine.formanalysis.infrastructure.persistence.mapper.TrendAnalysisMapper;
import org.flowengine.formanalysis.infrastructure.persistence.po.TrendAnalysisPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 趋势分析仓储实现
 * 
 * 20260417-陈伟华-表单分析模块：趋势分析仓储适配器实现
 */
@Component
@RequiredArgsConstructor
public class TrendAnalysisRepositoryAdapter implements TrendAnalysisRepository {

    private final TrendAnalysisMapper trendAnalysisMapper;

    @Override
    public TrendAnalysis save(TrendAnalysis trendAnalysis) {
        TrendAnalysisPO po = toPO(trendAnalysis);
        if (po.getId() == null) {
            trendAnalysisMapper.insert(po);
        } else {
            trendAnalysisMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public TrendAnalysis update(TrendAnalysis trendAnalysis) {
        TrendAnalysisPO po = toPO(trendAnalysis);
        trendAnalysisMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public Optional<TrendAnalysis> findById(Long id) {
        TrendAnalysisPO po = trendAnalysisMapper.selectById(id);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<TrendAnalysis> findByFormId(Integer formId) {
        return trendAnalysisMapper.selectByFormId(formId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<TrendAnalysis> findByIndicatorId(Integer indicatorId) {
        return trendAnalysisMapper.selectByIndicatorId(indicatorId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<TrendAnalysis> findByTimeDimension(String timeDimension) {
        return trendAnalysisMapper.selectByTimeDimension(timeDimension).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<TrendAnalysis> findByTimeRange(Integer formId, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) {
        return trendAnalysisMapper.selectByTimeRange(formId, startTime, endTime).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(Long id) {
        trendAnalysisMapper.deleteById(id);
    }

    @Override
    public void deleteByFormId(Integer formId) {
        trendAnalysisMapper.delete(new LambdaQueryWrapper<TrendAnalysisPO>()
                .eq(TrendAnalysisPO::getFormId, formId));
    }

    @Override
    public List<TrendAnalysis> batchSave(List<TrendAnalysis> trendAnalyses) {
        return trendAnalyses.stream()
                .map(this::save)
                .collect(Collectors.toList());
    }

    @Override
    public List<TrendAnalysis> findAnomalies(Integer formId, Double threshold) {
        return findByFormId(formId).stream()
                .filter(t -> t.isAnomaly(threshold))
                .collect(Collectors.toList());
    }

    @Override
    public long countByFormId(Integer formId) {
        return trendAnalysisMapper.countByFormId(formId);
    }

    private TrendAnalysis toDomain(TrendAnalysisPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, TrendAnalysis.class);
    }

    private TrendAnalysisPO toPO(TrendAnalysis trend) {
        if (trend == null) {
            return null;
        }
        return BeanUtil.copyProperties(trend, TrendAnalysisPO.class);
    }
}