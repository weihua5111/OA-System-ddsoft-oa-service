package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.Label;
import org.flowengine.asset.domain.model.repository.LabelRepository;
import org.flowengine.infrastructure.asset.mapper.LabelMapper;
import org.flowengine.infrastructure.asset.persistence.LabelPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class LabelRepositoryImpl implements LabelRepository {

    private final LabelMapper mapper;

    @Override
    public Label save(Label label) {
        LabelPO po = PoBridge.toPo(label, LabelPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = label.getRevision() == null ? 0 : label.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 标签记录已被他人修改，请刷新后重试");
            }
        }
        label.setId(po.getId());
        return label;
    }

    @Override
    public Optional<Label> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, Label.class));
    }

    @Override
    public List<Label> findByAssetId(String tenantId, Long assetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<LabelPO>()
                .eq(LabelPO::getTenantId, tenantId)
                .eq(LabelPO::getAssetId, assetId)
                .eq(LabelPO::getDelFlag, "0")
                .orderByDesc(LabelPO::getCreateTime)), Label.class);
    }

    @Override
    public Optional<Label> findActivePrimary(String tenantId, Long assetId) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<LabelPO>()
                .eq(LabelPO::getTenantId, tenantId)
                .eq(LabelPO::getAssetId, assetId)
                .eq(LabelPO::getIsPrimary, "1")
                .eq(LabelPO::getStatus, "ACTIVE")
                .eq(LabelPO::getDelFlag, "0")
                .last("LIMIT 1")))
                .map(po -> PoBridge.toDomain(po, Label.class));
    }

    @Override
    public void invalidate(String tenantId, Long id, Long operator) {
        mapper.update(new LabelPO(), new LambdaUpdateWrapper<LabelPO>()
                .eq(LabelPO::getTenantId, tenantId)
                .eq(LabelPO::getId, id)
                .set(LabelPO::getStatus, "INVALID")
                .set(LabelPO::getUpdateBy, operator)
                .set(LabelPO::getUpdateTime, LocalDateTime.now()));
    }
}
