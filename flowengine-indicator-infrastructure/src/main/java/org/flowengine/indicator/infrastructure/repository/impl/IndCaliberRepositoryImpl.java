package org.flowengine.indicator.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.indicator.domain.model.IndCaliber;
import org.flowengine.indicator.domain.model.IndCaliberVersion;
import org.flowengine.indicator.domain.repository.IndCaliberRepository;
import org.flowengine.indicator.infrastructure.mapper.IndCaliberMapper;
import org.flowengine.indicator.infrastructure.mapper.IndCaliberVersionMapper;
import org.flowengine.indicator.infrastructure.persistence.IndCaliberPO;
import org.flowengine.indicator.infrastructure.persistence.IndCaliberVersionPO;
import org.flowengine.indicator.infrastructure.persistence.converter.IndCaliberConverter;
import org.flowengine.indicator.infrastructure.persistence.converter.IndGovernanceConverter;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 口径仓储实现。列表页用 findByIndicatorIds 一次取回再分组，禁止逐指标 N+1。
 */
@RequiredArgsConstructor
@Repository
public class IndCaliberRepositoryImpl implements IndCaliberRepository {

    private final IndCaliberMapper mapper;
    private final IndCaliberVersionMapper versionMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public List<IndCaliber> findByIndicatorId(String indicatorId) {
        LambdaQueryWrapper<IndCaliberPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndCaliberPO::getIndicatorId, indicatorId)
            .eq(IndCaliberPO::getDelFlag, NOT_DELETED)
            .orderByAsc(IndCaliberPO::getSortNo);
        return mapper.selectList(wrapper).stream().map(IndCaliberConverter::toDomain).toList();
    }

    @Override
    public Map<String, List<IndCaliber>> findByIndicatorIds(Collection<String> indicatorIds) {
        Map<String, List<IndCaliber>> result = new HashMap<>();
        if (indicatorIds == null || indicatorIds.isEmpty()) {
            return result;
        }
        LambdaQueryWrapper<IndCaliberPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(IndCaliberPO::getIndicatorId, indicatorIds)
            .eq(IndCaliberPO::getDelFlag, NOT_DELETED)
            .orderByAsc(IndCaliberPO::getSortNo);
        for (IndCaliberPO po : mapper.selectList(wrapper)) {
            result.computeIfAbsent(po.getIndicatorId(), k -> new ArrayList<>())
                .add(IndCaliberConverter.toDomain(po));
        }
        return result;
    }

    @Override
    public LinkedHashMap<String, List<IndCaliberVersion>> findVersionGroups(String indicatorId) {
        LambdaQueryWrapper<IndCaliberVersionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(IndCaliberVersionPO::getIndicatorId, indicatorId)
            .orderByAsc(IndCaliberVersionPO::getId);
        LinkedHashMap<String, List<IndCaliberVersion>> groups = new LinkedHashMap<>();
        for (IndCaliberVersionPO po : versionMapper.selectList(wrapper)) {
            groups.computeIfAbsent(po.getCaliberName(), k -> new ArrayList<>())
                .add(IndGovernanceConverter.toCaliberVersion(po));
        }
        return groups;
    }

    @Override
    public void replaceAll(String indicatorId, List<IndCaliber> calibers) {
        // 软删旧行（保留历史可追溯），再按列表顺序插新行
        IndCaliberPO tomb = new IndCaliberPO();
        tomb.setDelFlag(IndWriteSupport.DELETED);
        tomb.setUpdateBy(IndWriteSupport.userId());
        tomb.setUpdateTime(IndWriteSupport.now());
        mapper.update(tomb, new LambdaQueryWrapper<IndCaliberPO>()
            .eq(IndCaliberPO::getIndicatorId, indicatorId)
            .eq(IndCaliberPO::getDelFlag, NOT_DELETED));
        if (calibers == null) {
            return;
        }
        int sortNo = 1;
        for (IndCaliber c : calibers) {
            IndCaliberPO po = IndCaliberConverter.toPO(indicatorId, c);
            po.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
            po.setSortNo(sortNo++);
            po.setDelFlag(NOT_DELETED);
            po.setTenantId(IndWriteSupport.tenantId());
            Long userId = IndWriteSupport.userId();
            java.time.LocalDateTime now = IndWriteSupport.now();
            po.setCreateBy(userId);
            po.setCreateTime(now);
            po.setUpdateBy(userId);
            po.setUpdateTime(now);
            mapper.insert(po);
        }
    }

    @Override
    public void appendVersion(String indicatorId, String caliberName, IndCaliberVersion version) {
        IndCaliberVersionPO po = IndGovernanceConverter.toCaliberVersionPO(indicatorId, caliberName, version);
        po.setChangedAt(IndWriteSupport.now());
        po.setTenantId(IndWriteSupport.tenantId());
        versionMapper.insert(po);
    }

    @Override
    public String findLatestVersion(String indicatorId, String caliberName) {
        // 版本只增不改，按插入序（id 升序）取最后一条即最新
        IndCaliberVersionPO po = versionMapper.selectOne(new LambdaQueryWrapper<IndCaliberVersionPO>()
            .eq(IndCaliberVersionPO::getIndicatorId, indicatorId)
            .eq(IndCaliberVersionPO::getCaliberName, caliberName)
            .orderByDesc(IndCaliberVersionPO::getId)
            .last("LIMIT 1"));
        return po != null ? po.getVersion() : null;
    }
}