package org.flowengine.community.infrastructure.knowledge.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.knowledge.KnowledgeAttachmentRepository;
import org.flowengine.community.domain.model.knowledge.aggregate.KnowledgeAttachment;
import org.flowengine.community.infrastructure.community.mapper.KnowledgeAttachmentMapper;
import org.flowengine.community.infrastructure.community.persistence.KnowledgeAttachmentPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 知识附件仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class KnowledgeAttachmentRepositoryImpl implements KnowledgeAttachmentRepository {

    private final BaseMapper<KnowledgeAttachmentPO> attachmentMapper;
    private final KnowledgeAttachmentMapper attachmentDetailMapper;

    @Override
    public Optional<KnowledgeAttachment> findById(Long id) {
        KnowledgeAttachmentPO po = attachmentMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<KnowledgeAttachment> findByDocumentId(Long documentId) {
        List<KnowledgeAttachmentPO> pos = attachmentDetailMapper.selectByDocumentId(documentId);
        return pos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<KnowledgeAttachment> findByDocumentIdAndType(Long documentId, Integer type) {
        List<KnowledgeAttachmentPO> pos = attachmentDetailMapper.selectByDocumentIdAndType(documentId, type);
        return pos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<KnowledgeAttachment> findList(Long documentId, String keyword, int pageNo, int pageSize) {
        var wrapper = new LambdaQueryWrapper<KnowledgeAttachmentPO>()
            .eq(KnowledgeAttachmentPO::getDocumentId, documentId)
            .like(keyword != null, KnowledgeAttachmentPO::getFileName, keyword)
            .orderByAsc(KnowledgeAttachmentPO::getSort);
        List<KnowledgeAttachmentPO> pos = attachmentMapper.selectPage(
            new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(pageNo, pageSize), wrapper
        ).getRecords();
        return pos.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public int count(Long documentId, String keyword) {
        var wrapper = new LambdaQueryWrapper<KnowledgeAttachmentPO>()
            .eq(KnowledgeAttachmentPO::getDocumentId, documentId)
            .like(keyword != null, KnowledgeAttachmentPO::getFileName, keyword);
        long count = attachmentMapper.selectCount(wrapper);
        return (int) count;
    }

    @Override
    public KnowledgeAttachment save(KnowledgeAttachment attachment) {
        KnowledgeAttachmentPO po = toPO(attachment);
        if (attachment.getId() == null) {
            attachmentMapper.insert(po);
            attachment.setId(po.getId());
        } else {
            attachmentMapper.updateById(po);
        }
        return attachment;
    }

    @Override
    public int batchSave(List<KnowledgeAttachment> attachments) {
        int count = 0;
        for (KnowledgeAttachment att : attachments) {
            KnowledgeAttachmentPO po = toPO(att);
            attachmentMapper.insert(po);
            att.setId(po.getId());
            count++;
        }
        return count;
    }

    @Override
    public KnowledgeAttachment update(KnowledgeAttachment attachment) {
        KnowledgeAttachmentPO po = toPO(attachment);
        attachmentMapper.updateById(po);
        return attachment;
    }

    @Override
    public void deleteById(Long id, String updateBy) {
        KnowledgeAttachmentPO po = new KnowledgeAttachmentPO();
        po.setId(id);
        po.setUpdateBy(updateBy);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("1");
        attachmentMapper.updateById(po);
    }

    @Override
    public int deleteByDocumentId(Long documentId, String updateBy) {
        return attachmentDetailMapper.deleteByDocumentId(documentId, updateBy);
    }

    @Override
    public int batchDelete(List<Long> ids, String updateBy) {
        int count = 0;
        for (Long id : ids) {
            deleteById(id, updateBy);
            count++;
        }
        return count;
    }

    @Override
    public int countByDocumentId(Long documentId) {
        Integer count = attachmentDetailMapper.countByDocumentId(documentId);
        return count != null ? count : 0;
    }

    @Override
    public long sumFileSizeByDocumentId(Long documentId) {
        Long size = attachmentDetailMapper.sumFileSizeByDocumentId(documentId);
        return size != null ? size : 0L;
    }

    private KnowledgeAttachment toDomain(KnowledgeAttachmentPO po) {
        KnowledgeAttachment att = new KnowledgeAttachment();
        att.setId(po.getId());
        att.setDocumentId(po.getDocumentId());
        att.setFileName(po.getFileName());
        att.setFileUrl(po.getFileUrl());
        att.setFileSize(po.getFileSize());
        att.setFileType(po.getFileType());
        att.setType(po.getType());
        att.setSort(po.getSort());
        att.setCreateBy(po.getCreateBy());
        att.setCreateTime(po.getCreateTime());
        att.setUpdateBy(po.getUpdateBy());
        att.setUpdateTime(po.getUpdateTime());
        att.setDelFlag(po.getDelFlag());
        return att;
    }

    private KnowledgeAttachmentPO toPO(KnowledgeAttachment att) {
        KnowledgeAttachmentPO po = new KnowledgeAttachmentPO();
        if (att.getId() != null) {
            po.setId(att.getId());
        }
        po.setDocumentId(att.getDocumentId());
        po.setFileName(att.getFileName());
        po.setFileUrl(att.getFileUrl());
        po.setFileSize(att.getFileSize());
        po.setFileType(att.getFileType());
        po.setType(att.getType());
        po.setSort(att.getSort());
        po.setCreateBy(att.getCreateBy());
        po.setCreateTime(att.getCreateTime());
        po.setUpdateBy(att.getUpdateBy());
        po.setUpdateTime(att.getUpdateTime());
        po.setDelFlag(att.getDelFlag());
        return po;
    }
}
