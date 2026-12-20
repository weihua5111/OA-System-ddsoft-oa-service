package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.AssetGroup;
import org.flowengine.asset.domain.model.query.GroupQuery;
import org.flowengine.asset.domain.model.repository.AssetGroupRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.asset.mapper.AssetGroupMapper;
import org.flowengine.infrastructure.asset.persistence.AssetGroupPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AssetGroupRepositoryImpl implements AssetGroupRepository {

    private final AssetGroupMapper mapper;

    @Override
    public AssetGroup save(AssetGroup group) {
        AssetGroupPO po = PoBridge.toPo(group, AssetGroupPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = group.getRevision() == null ? 0 : group.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 资产组已被他人修改，请刷新后重试");
            }
        }
        group.setId(po.getId());
        return group;
    }

    @Override
    public Optional<AssetGroup> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, AssetGroup.class));
    }

    @Override
    public Optional<AssetGroup> findByGroupNo(String tenantId, String groupNo) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<AssetGroupPO>()
                .eq(AssetGroupPO::getTenantId, tenantId)
                .eq(AssetGroupPO::getGroupNo, groupNo)
                .eq(AssetGroupPO::getDelFlag, "0")
                .last("LIMIT 1")))
                .map(po -> PoBridge.toDomain(po, AssetGroup.class));
    }

    @Override
    public PageResult<AssetGroup> selectPage(String tenantId, int pageNum, int pageSize, GroupQuery query) {
        LambdaQueryWrapper<AssetGroupPO> w = new LambdaQueryWrapper<AssetGroupPO>()
                .eq(AssetGroupPO::getTenantId, tenantId)
                .eq(AssetGroupPO::getDelFlag, "0");
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.like(AssetGroupPO::getGroupName, query.keyword());
        }
        if (query.type() != null && !query.type().isBlank()) {
            w.eq(AssetGroupPO::getGroupType, query.type());
        }
        IPage<AssetGroupPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(PoBridge.toDomains(page.getRecords(), AssetGroup.class),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public void logicalDeleteById(Long id) {
        mapper.update(new AssetGroupPO(), new LambdaUpdateWrapper<AssetGroupPO>()
                .eq(AssetGroupPO::getId, id)
                .set(AssetGroupPO::getDelFlag, "1"));
    }
}
