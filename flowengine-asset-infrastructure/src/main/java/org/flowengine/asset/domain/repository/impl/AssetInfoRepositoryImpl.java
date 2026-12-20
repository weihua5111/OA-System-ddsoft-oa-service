package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.query.AssetInfoQuery;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetInfoMapper;
import org.flowengine.infrastructure.asset.persistence.AssetInfoPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 台账仓储。20261219-chenweihua：排序字段走白名单方法引用，
 * 前端列名不进 SQL 片段；子树条件由应用层展开后一次 IN 查询，禁止递归查库。
 */
@Repository
@RequiredArgsConstructor
public class AssetInfoRepositoryImpl implements AssetInfoRepository {

    private static final Map<String, SFunction<AssetInfoPO, ?>> SORT_COLUMNS = Map.of(
            "assetNo", AssetInfoPO::getAssetNo,
            "assetName", AssetInfoPO::getAssetName,
            "categoryId", AssetInfoPO::getCategoryId,
            "status", AssetInfoPO::getStatus,
            "enableDate", AssetInfoPO::getEnableDate,
            "nextMaintDate", AssetInfoPO::getNextMaintDate,
            "createTime", AssetInfoPO::getCreateTime);

    private final AssetInfoMapper mapper;

    @Override
    public AssetInfo save(AssetInfo info) {
        AssetInfoPO po = PoBridge.toPo(info, AssetInfoPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = info.getRevision() == null ? 0 : info.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 资产卡片已被他人修改，请刷新后重试");
            }
        }
        info.setId(po.getId());
        return info;
    }

    @Override
    public Optional<AssetInfo> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, AssetInfo.class));
    }

    @Override
    public PageResult<AssetInfo> selectPage(String tenantId, int pageNum, int pageSize, AssetInfoQuery query) {
        LambdaQueryWrapper<AssetInfoPO> w = buildWhere(tenantId, query);
        IPage<AssetInfoPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetInfo.class),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<AssetInfo> findByIds(String tenantId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetInfoPO>()
                .eq(AssetInfoPO::getTenantId, tenantId)
                .eq(AssetInfoPO::getDelFlag, "0")
                .in(AssetInfoPO::getId, ids)), AssetInfo.class);
    }

    @Override
    public long countByLocationIds(String tenantId, List<Long> locationIds) {
        if (locationIds == null || locationIds.isEmpty()) {
            return 0L;
        }
        return mapper.selectCount(new LambdaQueryWrapper<AssetInfoPO>()
                .eq(AssetInfoPO::getTenantId, tenantId)
                .eq(AssetInfoPO::getDelFlag, "0")
                .in(AssetInfoPO::getLocationId, locationIds));
    }

    @Override
    public List<AssetInfo> findForExport(String tenantId, AssetInfoQuery query, int limit) {
        LambdaQueryWrapper<AssetInfoPO> w = buildWhere(tenantId, query).last("LIMIT " + limit);
        return PoBridge.toDomains(mapper.selectList(w), AssetInfo.class);
    }

    private LambdaQueryWrapper<AssetInfoPO> buildWhere(String tenantId, AssetInfoQuery query) {
        LambdaQueryWrapper<AssetInfoPO> w = new LambdaQueryWrapper<AssetInfoPO>()
                .eq(AssetInfoPO::getTenantId, tenantId)
                .eq(AssetInfoPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.and(x -> x.like(AssetInfoPO::getAssetNo, query.keyword())
                    .or().like(AssetInfoPO::getAssetName, query.keyword()));
        }
        if (query.categoryIds() != null && !query.categoryIds().isEmpty()) {
            w.in(AssetInfoPO::getCategoryId, query.categoryIds());
        }
        if (query.locationIds() != null && !query.locationIds().isEmpty()) {
            w.in(AssetInfoPO::getLocationId, query.locationIds());
        }
        if (query.deptId() != null) {
            w.eq(AssetInfoPO::getDeptId, query.deptId());
        }
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(AssetInfoPO::getStatus, query.status());
        }
        if (query.useStatus() != null && !query.useStatus().isBlank()) {
            w.eq(AssetInfoPO::getUseStatus, query.useStatus());
        }
        if (query.ownerUserId() != null) {
            w.eq(AssetInfoPO::getOwnerUserId, query.ownerUserId());
        }
        if (query.criticality() != null && !query.criticality().isBlank()) {
            w.eq(AssetInfoPO::getCriticality, query.criticality());
        }
        if (query.sort() != null && !query.sort().isBlank()) {
            applySort(w, query.sort());
        } else {
            w.orderByDesc(AssetInfoPO::getCreateTime);
        }
        return w;
    }

    private void applySort(LambdaQueryWrapper<AssetInfoPO> wrapper, String sort) {
        String[] parts = sort.split(":", -1);
        SFunction<AssetInfoPO, ?> column = SORT_COLUMNS.get(parts[0]);
        if (column == null || (parts.length > 1 && !"asc".equals(parts[1]) && !"desc".equals(parts[1]))) {
            throw new ServiceException("[ASSET_001] 排序字段或方向非法");
        }
        if (parts.length > 1 && "desc".equals(parts[1])) {
            wrapper.orderByDesc(column);
        } else {
            wrapper.orderByAsc(column);
        }
    }
}
