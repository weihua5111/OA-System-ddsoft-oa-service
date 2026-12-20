package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.LabelGenerateDTO;
import org.flowengine.asset.application.vo.LabelVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.Label;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.LabelRepository;
import org.flowengine.asset.domain.service.LabelPolicy;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class LabelAppService {

    @Value("${asset.label.base-url:}")
    private String baseUrl;

    private final LabelRepository repository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;

    public List<LabelVO> list(AssetContext ctx, String assetId) {
        Long id = AssetIds.parse(assetId);
        requireAsset(id);
        return repository.findByAssetId(ctx.tenantId(), id).stream()
                .map(AssetAssembler::label).toList();
    }

    public LabelVO generate(AssetContext ctx, String assetId, LabelGenerateDTO dto) {
        Long id = AssetIds.parse(assetId);
        AssetInfo info = requireAsset(id);
        String reason = LabelPolicy.assertReason(dto.reason());
        String type = LabelPolicy.assertLabelType(dto.labelType());
        repository.findActivePrimary(ctx.tenantId(), id).ifPresent(primary -> {
            LabelPolicy.assertSinglePrimary(1);
            repository.invalidate(ctx.tenantId(), primary.getId(), ctx.userId());
            logWriter.audit(ctx, "fe_asset_label", primary.getId(), "INVALID",
                    Map.of("status", primary.getStatus()), Map.of("status", "INVALID"));
        });
        Label label = new Label();
        label.setTenantId(ctx.tenantId());
        label.setAssetId(id);
        label.setLabelNo(LabelPolicy.labelNo(info.getAssetNo(), System.currentTimeMillis() % 10000));
        label.setLabelType(type);
        label.setIsPrimary("1");
        label.setStatus("ACTIVE");
        label.setReason(reason);
        label.setQrPayload(LabelPolicy.qrPayload(baseUrl, info.getAssetNo()));
        label.setCreateBy(ctx.userId());
        label.setCreateTime(LocalDateTime.now());
        Label saved = repository.save(label);
        logWriter.audit(ctx, "fe_asset_label", saved.getId(), "ADD", Map.of(),
                Map.of("labelNo", saved.getLabelNo(), "reason", reason));
        logWriter.event(ctx, info, EventType.LABEL_GENERATED.code(), null, saved.getLabelNo(), reason);
        return AssetAssembler.label(saved);
    }

    private AssetInfo requireAsset(Long id) {
        return infoRepository.findById(id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 资产不存在或已删除"));
    }
}
