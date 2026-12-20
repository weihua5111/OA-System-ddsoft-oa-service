package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.ModelSaveDTO;
import org.flowengine.asset.application.vo.ModelVO;
import org.flowengine.asset.domain.model.entity.Model;
import org.flowengine.asset.domain.model.repository.BrandRepository;
import org.flowengine.asset.domain.model.repository.ModelRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class ModelAppService {

    private final ModelRepository repository;
    private final BrandRepository brandRepository;
    private final AssetLogWriter logWriter;

    public List<ModelVO> list(AssetContext ctx, String brandId, String keyword) {
        return repository.findAll(ctx.tenantId(), AssetIds.parseOptional(brandId), keyword).stream()
                .map(MasterDataAssembler::model).toList();
    }

    public ModelVO add(AssetContext ctx, ModelSaveDTO dto) {
        requireText(dto.modelCode(), "型号编码");
        requireText(dto.modelName(), "型号名称");
        Long brandId = AssetIds.parse(dto.brandId());
        brandRepository.findById(brandId)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 品牌不存在"));
        if (repository.findByBrandAndCode(ctx.tenantId(), brandId, dto.modelCode()).isPresent()) {
            throw new ServiceException("[ASSET_008] 同一品牌下型号编码已存在");
        }
        Model model = new Model();
        model.setTenantId(ctx.tenantId());
        model.setBrandId(brandId);
        model.setModelCode(dto.modelCode());
        model.setModelName(dto.modelName());
        model.setStatus("0");
        model.setCreateBy(ctx.userId());
        model.setCreateTime(LocalDateTime.now());
        Model saved = repository.save(model);
        logWriter.audit(ctx, "fe_asset_model", saved.getId(), "ADD", Map.of(),
                Map.of("modelCode", saved.getModelCode(), "modelName", saved.getModelName()));
        return MasterDataAssembler.model(saved);
    }

    private void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[ASSET_001] " + name + "不能为空");
        }
    }
}
