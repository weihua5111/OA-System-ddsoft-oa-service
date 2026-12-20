package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.Brand;
import org.flowengine.asset.domain.model.repository.BrandRepository;
import org.flowengine.infrastructure.asset.mapper.BrandMapper;
import org.flowengine.infrastructure.asset.persistence.BrandPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class BrandRepositoryImpl implements BrandRepository {

    private final BrandMapper mapper;

    @Override
    public Brand save(Brand brand) {
        BrandPO po = PoBridge.toPo(brand, BrandPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = brand.getRevision() == null ? 0 : brand.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 品牌已被他人修改，请刷新后重试");
            }
        }
        brand.setId(po.getId());
        return brand;
    }

    @Override
    public Optional<Brand> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, Brand.class));
    }

    @Override
    public List<Brand> findAll(String tenantId, String keyword) {
        LambdaQueryWrapper<BrandPO> w = new LambdaQueryWrapper<BrandPO>()
                .eq(BrandPO::getTenantId, tenantId)
                .eq(BrandPO::getDelFlag, "0");
        if (keyword != null && !keyword.isBlank()) {
            w.like(BrandPO::getBrandName, keyword);
        }
        w.orderByAsc(BrandPO::getBrandCode);
        return PoBridge.toDomains(mapper.selectList(w), Brand.class);
    }

    @Override
    public Optional<Brand> findByCode(String tenantId, String brandCode) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<BrandPO>()
                .eq(BrandPO::getTenantId, tenantId)
                .eq(BrandPO::getBrandCode, brandCode)
                .eq(BrandPO::getDelFlag, "0")
                .last("LIMIT 1")))
                .map(po -> PoBridge.toDomain(po, Brand.class));
    }
}
