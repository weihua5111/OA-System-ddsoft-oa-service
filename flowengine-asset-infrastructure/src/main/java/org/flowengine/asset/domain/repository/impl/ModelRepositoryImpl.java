package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.Model;
import org.flowengine.asset.domain.model.repository.ModelRepository;
import org.flowengine.infrastructure.asset.mapper.ModelMapper;
import org.flowengine.infrastructure.asset.persistence.ModelPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ModelRepositoryImpl implements ModelRepository {

    private final ModelMapper mapper;

    @Override
    public Model save(Model model) {
        ModelPO po = PoBridge.toPo(model, ModelPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = model.getRevision() == null ? 0 : model.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 型号已被他人修改，请刷新后重试");
            }
        }
        model.setId(po.getId());
        return model;
    }

    @Override
    public Optional<Model> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, Model.class));
    }

    @Override
    public List<Model> findAll(String tenantId, Long brandId, String keyword) {
        LambdaQueryWrapper<ModelPO> w = new LambdaQueryWrapper<ModelPO>()
                .eq(ModelPO::getTenantId, tenantId)
                .eq(ModelPO::getDelFlag, "0");
        if (brandId != null) {
            w.eq(ModelPO::getBrandId, brandId);
        }
        if (keyword != null && !keyword.isBlank()) {
            w.like(ModelPO::getModelName, keyword);
        }
        w.orderByAsc(ModelPO::getModelCode);
        return PoBridge.toDomains(mapper.selectList(w), Model.class);
    }

    @Override
    public Optional<Model> findByBrandAndCode(String tenantId, Long brandId, String modelCode) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<ModelPO>()
                .eq(ModelPO::getTenantId, tenantId)
                .eq(ModelPO::getBrandId, brandId)
                .eq(ModelPO::getModelCode, modelCode)
                .eq(ModelPO::getDelFlag, "0")
                .last("LIMIT 1")))
                .map(po -> PoBridge.toDomain(po, Model.class));
    }
}
