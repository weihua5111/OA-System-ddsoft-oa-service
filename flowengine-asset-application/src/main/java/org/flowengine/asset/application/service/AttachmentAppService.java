package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.AttachmentSaveDTO;
import org.flowengine.asset.application.vo.AttachmentVO;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.Attachment;
import org.flowengine.asset.domain.model.repository.AssetInfoRepository;
import org.flowengine.asset.domain.model.repository.AttachmentRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class AttachmentAppService {

    private final AttachmentRepository repository;
    private final AssetInfoRepository infoRepository;
    private final AssetLogWriter logWriter;

    public List<AttachmentVO> list(AssetContext ctx, String assetId) {
        Long id = AssetIds.parse(assetId);
        requireAsset(id);
        return repository.findByAssetId(ctx.tenantId(), id).stream()
                .map(AssetAssembler::attachment).toList();
    }

    public AttachmentVO upload(AssetContext ctx, String assetId, AttachmentSaveDTO dto) {
        Long id = AssetIds.parse(assetId);
        AssetInfo info = requireAsset(id);
        if (dto.fileId() == null || dto.fileName() == null || dto.fileName().isBlank()) {
            throw new ServiceException("[ASSET_001] 文件 ID 与文件名不能为空");
        }
        Attachment attachment = new Attachment();
        attachment.setTenantId(ctx.tenantId());
        attachment.setAssetId(id);
        attachment.setFileId(parseFileId(dto.fileId()));
        attachment.setFileName(dto.fileName());
        attachment.setFileType(dto.fileType());
        attachment.setFileSize(dto.fileSize());
        attachment.setCreateBy(ctx.userId());
        attachment.setCreateTime(LocalDateTime.now());
        Attachment saved = repository.save(attachment);
        logWriter.audit(ctx, "fe_asset_attachment", saved.getId(), "ADD", Map.of(),
                Map.of("fileName", saved.getFileName()));
        logWriter.event(ctx, info, EventType.ATTACHMENT_ADDED.code(), null, saved.getFileName(), null);
        return AssetAssembler.attachment(saved);
    }

    public void remove(AssetContext ctx, String assetId, String fid) {
        Long id = AssetIds.parse(assetId);
        AssetInfo info = requireAsset(id);
        Attachment attachment = repository.findById(AssetIds.parse(fid))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 附件不存在"));
        if (!id.equals(attachment.getAssetId())) {
            throw new ServiceException("[ASSET_008] 附件不属于该资产");
        }
        repository.logicalDeleteById(attachment.getId());
        logWriter.audit(ctx, "fe_asset_attachment", attachment.getId(), "REMOVE",
                Map.of("fileName", attachment.getFileName()), Map.of());
        logWriter.event(ctx, info, EventType.ATTACHMENT_REMOVED.code(), attachment.getFileName(), null, null);
    }

    private AssetInfo requireAsset(Long id) {
        return infoRepository.findById(id)
                .orElseThrow(() -> new ServiceException("[ASSET_002] 资产不存在或已删除"));
    }

    private Long parseFileId(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            throw new ServiceException("[ASSET_001] 文件 ID 格式错误");
        }
    }
}
