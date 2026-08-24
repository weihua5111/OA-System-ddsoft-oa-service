package org.flowengine.formanalysis.infrastructure.persistence.adapter;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.formanalysis.domain.model.aggregate.IndicatorConfig;
import org.flowengine.formanalysis.domain.repository.IndicatorConfigRepository;
import org.flowengine.formanalysis.infrastructure.persistence.mapper.IndicatorConfigMapper;
import org.flowengine.formanalysis.infrastructure.persistence.po.IndicatorConfigPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 指标配置仓储实现
 * 
 * 20260417-陈伟华-表单分析模块：指标配置仓储适配器实现
 */
@Component
@RequiredArgsConstructor
public class IndicatorConfigRepositoryAdapter implements IndicatorConfigRepository {

    private final IndicatorConfigMapper indicatorConfigMapper;

    @Override
    public IndicatorConfig save(IndicatorConfig indicator) {
        IndicatorConfigPO po = toPO(indicator);
        if (po.getId() == null) {
            indicatorConfigMapper.insert(po);
        } else {
            indicatorConfigMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public IndicatorConfig update(IndicatorConfig indicator) {
        IndicatorConfigPO po = toPO(indicator);
        indicatorConfigMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public Optional<IndicatorConfig> findById(Long id) {
        IndicatorConfigPO po = indicatorConfigMapper.selectById(id);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<IndicatorConfig> findByFormId(Integer formId) {
        return indicatorConfigMapper.selectByFormId(formId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<IndicatorConfig> findByCategoryId(String categoryId) {
        return indicatorConfigMapper.selectByCategoryId(categoryId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<IndicatorConfig> findByWarningStatus(String warningStatus) {
        return indicatorConfigMapper.selectByWarningStatus(warningStatus).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<IndicatorConfig> findFollowedByUser(String userId) {
        return indicatorConfigMapper.selectFollowedByUser(userId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<IndicatorConfig> findAccessibleByUser(String userId, List<Long> deptIds) {
        List<IndicatorConfig> allIndicators = indicatorConfigMapper.selectList(null).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());

        return allIndicators.stream()
                .filter(i -> i.hasAccess(userId, deptIds))
                .collect(Collectors.toList());
    }

    @Override
    public Optional<IndicatorConfig> findByIndicatorCode(String indicatorCode) {
        IndicatorConfigPO po = indicatorConfigMapper.selectByIndicatorCode(indicatorCode);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public void deleteById(Long id) {
        indicatorConfigMapper.deleteById(id);
    }

    @Override
    public void deleteByFormId(Integer formId) {
        indicatorConfigMapper.deleteById(null);
    }

    @Override
    public List<IndicatorConfig> batchSave(List<IndicatorConfig> indicators) {
        return indicators.stream()
                .map(this::save)
                .collect(Collectors.toList());
    }

    @Override
    public long countByFormId(Integer formId) {
        return indicatorConfigMapper.countByFormId(formId);
    }

    @Override
    public long countByWarningStatus(String warningStatus) {
        return indicatorConfigMapper.countByWarningStatus(warningStatus);
    }

    @Override
    public long countFollowedByUser(String userId) {
        return indicatorConfigMapper.countFollowedByUser(userId);
    }

    private IndicatorConfig toDomain(IndicatorConfigPO po) {
        if (po == null) {
            return null;
        }
        return BeanUtil.copyProperties(po, IndicatorConfig.class);
    }

    private IndicatorConfigPO toPO(IndicatorConfig indicator) {
        if (indicator == null) {
            return null;
        }
        return BeanUtil.copyProperties(indicator, IndicatorConfigPO.class);
    }
}