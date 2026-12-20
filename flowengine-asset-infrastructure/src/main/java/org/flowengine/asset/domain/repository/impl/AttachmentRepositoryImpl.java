package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.Attachment;
import org.flowengine.asset.domain.model.repository.AttachmentRepository;
import org.flowengine.infrastructure.asset.mapper.AttachmentMapper;
import org.flowengine.infrastructure.asset.persistence.AttachmentPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

// 20261219-chenweihua：与 workflow 模块同名仓储显式区分 Bean 名，避免启动时 ConflictingBeanDefinitionException
@Repository("assetAttachmentRepositoryImpl")
@RequiredArgsConstructor
public class AttachmentRepositoryImpl implements AttachmentRepository {

    private final AttachmentMapper mapper;

    @Override
    public Attachment save(Attachment attachment) {
        AttachmentPO po = PoBridge.toPo(attachment, AttachmentPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = attachment.getRevision() == null ? 0 : attachment.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 附件记录已被他人修改，请刷新后重试");
            }
        }
        attachment.setId(po.getId());
        return attachment;
    }

    @Override
    public Optional<Attachment> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, Attachment.class));
    }

    @Override
    public List<Attachment> findByAssetId(String tenantId, Long assetId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<AttachmentPO>()
                .eq(AttachmentPO::getTenantId, tenantId)
                .eq(AttachmentPO::getAssetId, assetId)
                .eq(AttachmentPO::getDelFlag, "0")
                .orderByDesc(AttachmentPO::getCreateTime)), Attachment.class);
    }

    @Override
    public void logicalDeleteById(Long id) {
        mapper.update(new AttachmentPO(), new LambdaUpdateWrapper<AttachmentPO>()
                .eq(AttachmentPO::getId, id)
                .set(AttachmentPO::getDelFlag, "1"));
    }
}
