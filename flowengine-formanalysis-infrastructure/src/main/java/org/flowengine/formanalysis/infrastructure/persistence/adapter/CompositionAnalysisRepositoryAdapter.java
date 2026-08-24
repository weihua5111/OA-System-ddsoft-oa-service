package org.flowengine.formanalysis.infrastructure.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.formanalysis.domain.model.aggregate.CompositionAnalysis;
import org.flowengine.formanalysis.domain.repository.CompositionAnalysisRepository;
import org.flowengine.formanalysis.infrastructure.persistence.mapper.CompositionAnalysisMapper;
import org.flowengine.formanalysis.infrastructure.persistence.po.CompositionAnalysisPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 组成分析仓储实现
 * 
 * 20260417-陈伟华-表单分析模块：组成分析仓储适配器实现
 */
@Component
@RequiredArgsConstructor
public class CompositionAnalysisRepositoryAdapter implements CompositionAnalysisRepository {

    private final CompositionAnalysisMapper compositionAnalysisMapper;

    @Override
    public CompositionAnalysis save(CompositionAnalysis composition) {
        CompositionAnalysisPO po = toPO(composition);
        if (po.getId() == null) {
            compositionAnalysisMapper.insert(po);
        } else {
            compositionAnalysisMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public CompositionAnalysis update(CompositionAnalysis composition) {
        CompositionAnalysisPO po = toPO(composition);
        compositionAnalysisMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public Optional<CompositionAnalysis> findById(Long id) {
        CompositionAnalysisPO po = compositionAnalysisMapper.selectById(id);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<CompositionAnalysis> findByFormId(Integer formId) {
        return compositionAnalysisMapper.selectByFormId(formId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<CompositionAnalysis> findByReportId(Integer reportId) {
        return compositionAnalysisMapper.selectByReportId(reportId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<CompositionAnalysis> findByTimeRange(Integer formId, java.time.LocalDateTime startTime, java.time.LocalDateTime endTime) {
        return compositionAnalysisMapper.selectByTimeRange(formId, startTime, endTime).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(Long id) {
        compositionAnalysisMapper.deleteById(id);
    }

    @Override
    public void deleteByFormId(Integer formId) {
        compositionAnalysisMapper.deleteById(null);
    }

    @Override
    public List<CompositionAnalysis> batchSave(List<CompositionAnalysis> compositions) {
        return compositions.stream()
                .map(this::save)
                .collect(Collectors.toList());
    }

    @Override
    public List<CompositionAnalysis> findAbnormalPercentage(Integer formId, Double minPercentage) {
        return findByFormId(formId).stream()
                .filter(c -> c.getMaxGroupPercentage() != null
                        && c.getMaxGroupPercentage() < minPercentage)
                .collect(Collectors.toList());
    }

    @Override
    public long countByFormId(Integer formId) {
        return compositionAnalysisMapper.countByFormId(formId);
    }

    private CompositionAnalysis toDomain(CompositionAnalysisPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, CompositionAnalysis.class);
    }

    private CompositionAnalysisPO toPO(CompositionAnalysis composition) {
        if (composition == null) {
            return null;
        }
        return BeanUtil.copyProperties(composition, CompositionAnalysisPO.class);
    }
}