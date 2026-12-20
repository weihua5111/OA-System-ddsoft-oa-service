package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.query.CategoryQuery;
import org.flowengine.asset.domain.model.repository.AssetCategoryRepository;
import org.flowengine.infrastructure.asset.mapper.AssetCategoryMapper;
import org.flowengine.infrastructure.asset.mapper.AssetInfoMapper;
import org.flowengine.infrastructure.asset.persistence.AssetCategoryPO;
import org.flowengine.infrastructure.asset.persistence.AssetInfoPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetCategoryRepositoryImpl implements AssetCategoryRepository {

    private final AssetCategoryMapper mapper;
    private final AssetInfoMapper assetInfoMapper;

    @Override
    public AssetCategory save(AssetCategory category) {
        AssetCategoryPO po = PoBridge.toPo(category, AssetCategoryPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = category.getRevision() == null ? 0 : category.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 分类已被他人修改，请刷新后重试");
            }
        }
        category.setId(po.getId());
        return category;
    }

    @Override
    public Optional<AssetCategory> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, AssetCategory.class));
    }

    @Override
    public List<AssetCategory> findAll(String tenantId, CategoryQuery query) {
        LambdaQueryWrapper<AssetCategoryPO> w = new LambdaQueryWrapper<AssetCategoryPO>()
                .eq(AssetCategoryPO::getTenantId, tenantId)
                .eq(AssetCategoryPO::getDelFlag, "0");
        if (query.parentId() != null) {
            w.eq(AssetCategoryPO::getParentId, query.parentId());
        }
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(AssetCategoryPO::getStatus, query.status());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.like(AssetCategoryPO::getCategoryName, query.keyword());
        }
        w.orderByAsc(AssetCategoryPO::getSortOrder);
        return PoBridge.toDomains(mapper.selectList(w), AssetCategory.class);
    }

    @Override
    public List<AssetCategory> findByIds(String tenantId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AssetCategoryPO>()
                .eq(AssetCategoryPO::getTenantId, tenantId)
                .eq(AssetCategoryPO::getDelFlag, "0")
                .in(AssetCategoryPO::getId, ids)), AssetCategory.class);
    }

    @Override
    public int countChildren(String tenantId, Long parentId) {
        return mapper.selectCount(new LambdaQueryWrapper<AssetCategoryPO>()
                .eq(AssetCategoryPO::getTenantId, tenantId)
                .eq(AssetCategoryPO::getDelFlag, "0")
                .eq(AssetCategoryPO::getParentId, parentId)).intValue();
    }

    @Override
    public long countAssets(String tenantId, List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return 0L;
        }
        return assetInfoMapper.selectCount(new LambdaQueryWrapper<AssetInfoPO>()
                .eq(AssetInfoPO::getTenantId, tenantId)
                .eq(AssetInfoPO::getDelFlag, "0")
                .in(AssetInfoPO::getCategoryId, categoryIds));
    }

    @Override
    public void logicalDeleteById(Long id) {
        LambdaUpdateWrapper<AssetCategoryPO> w = new LambdaUpdateWrapper<AssetCategoryPO>()
                .eq(AssetCategoryPO::getId, id)
                .set(AssetCategoryPO::getDelFlag, "1");
        mapper.update(new AssetCategoryPO(), w);
    }
}
