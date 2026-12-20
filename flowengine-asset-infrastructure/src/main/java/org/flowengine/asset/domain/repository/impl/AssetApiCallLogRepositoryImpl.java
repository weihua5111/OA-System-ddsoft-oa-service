package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetApiCallLog;
import org.flowengine.asset.domain.model.query.ApiCallLogQuery;
import org.flowengine.asset.domain.model.repository.AssetApiCallLogRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetApiCallLogMapper;
import org.flowengine.infrastructure.asset.persistence.AssetApiCallLogPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetApiCallLogRepositoryImpl implements AssetApiCallLogRepository {

    private final AssetApiCallLogMapper mapper;

    @Override
    public AssetApiCallLog save(AssetApiCallLog entity) {
        AssetApiCallLogPO po = PoBridge.toPo(entity, AssetApiCallLogPO.class);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<AssetApiCallLog> findById(String tenantId, Long id) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetApiCallLogPO>()
                .eq(AssetApiCallLogPO::getTenantId, tenantId)
                .eq(AssetApiCallLogPO::getDelFlag, "0")
                .eq(AssetApiCallLogPO::getId, id)))
                .map(po -> PoBridge.toDomain(po, AssetApiCallLog.class));
    }

    @Override
    public List<AssetApiCallLog> findByAccessKey(String tenantId, String accessKey) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetApiCallLogPO>()
                .eq(AssetApiCallLogPO::getTenantId, tenantId)
                .eq(AssetApiCallLogPO::getDelFlag, "0")
                .eq(AssetApiCallLogPO::getAccessKey, accessKey)
                ), AssetApiCallLog.class);
    }

    @Override
    public PageResult<AssetApiCallLog> selectPage(String tenantId, int pageNum, int pageSize, ApiCallLogQuery query) {
        LambdaQueryWrapper<AssetApiCallLogPO> w = new LambdaQueryWrapper<AssetApiCallLogPO>()
                .eq(AssetApiCallLogPO::getTenantId, tenantId)
                .eq(AssetApiCallLogPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) w.like(AssetApiCallLogPO::getAccessKey, query.keyword());
        if (query.accessKey() != null && !query.accessKey().isBlank()) w.eq(AssetApiCallLogPO::getAccessKey, query.accessKey());
        if (query.successFlag() != null && !query.successFlag().isBlank()) w.eq(AssetApiCallLogPO::getSuccessFlag, query.successFlag());
        w.orderByDesc(AssetApiCallLogPO::getCreateTime);
        IPage<AssetApiCallLogPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetApiCallLog.class),
                page.getTotal(), pageNum, pageSize);
    }
}
