package org.flowengine.asset.domain.model.repository;

import org.flowengine.asset.domain.model.entity.Attachment;

import java.util.List;
import java.util.Optional;

public interface AttachmentRepository {

    Attachment save(Attachment attachment);

    Optional<Attachment> findById(Long id);

    List<Attachment> findByAssetId(String tenantId, Long assetId);

    void logicalDeleteById(Long id);
}
