package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.BrandSaveDTO;
import org.flowengine.asset.application.vo.BrandVO;
import org.flowengine.asset.domain.model.entity.Brand;
import org.flowengine.asset.domain.model.repository.BrandRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class BrandAppService {

    private final BrandRepository repository;
    private final AssetLogWriter logWriter;

    public java.util.List<BrandVO> list(AssetContext ctx, String keyword) {
        return repository.findAll(ctx.tenantId(), keyword).stream()
                .map(MasterDataAssembler::brand).toList();
    }

    public BrandVO add(AssetContext ctx, BrandSaveDTO dto) {
        requireText(dto.brandCode(), "品牌编码");
        requireText(dto.brandName(), "品牌名称");
        if (repository.findByCode(ctx.tenantId(), dto.brandCode()).isPresent()) {
            throw new ServiceException("[ASSET_008] 品牌编码已存在");
        }
        Brand brand = new Brand();
        brand.setTenantId(ctx.tenantId());
        brand.setBrandCode(dto.brandCode());
        brand.setBrandName(dto.brandName());
        brand.setStatus("0");
        brand.setCreateBy(ctx.userId());
        brand.setCreateTime(LocalDateTime.now());
        Brand saved = repository.save(brand);
        logWriter.audit(ctx, "fe_asset_brand", saved.getId(), "ADD", Map.of(),
                Map.of("brandCode", saved.getBrandCode(), "brandName", saved.getBrandName()));
        return MasterDataAssembler.brand(saved);
    }

    private void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] " + name + "不能为空");
        }
    }
}
