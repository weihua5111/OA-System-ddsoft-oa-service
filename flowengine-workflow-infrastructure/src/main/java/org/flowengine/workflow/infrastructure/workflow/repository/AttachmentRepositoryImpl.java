package org.flowengine.workflow.infrastructure.workflow.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.attachment.Attachment;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.AttachmentMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.AttachmentPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 附件仓储实现。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AttachmentRepositoryImpl implements AttachmentRepository {

    private final AttachmentMapper attachmentMapper;

    @Override
    public Attachment save(Attachment attachment) {
        AttachmentPO po = toPO(attachment);
        attachmentMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public Attachment update(Attachment attachment) {
        AttachmentPO po = toPO(attachment);
        attachmentMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public Optional<Attachment> findById(Long id) {
        return Optional.ofNullable(attachmentMapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public Optional<Attachment> findByFileId(String fileId) {
        return Optional.ofNullable(attachmentMapper.selectByFileId(fileId)).map(this::toDomain);
    }

    @Override
    public List<Attachment> findByInstId(String instId) {
        return attachmentMapper.selectByInstId(instId).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Attachment> findByStepId(String stepId) {
        return attachmentMapper.selectByStepId(stepId).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Attachment> findByInstIdAndStepId(String instId, String stepId) {
        return attachmentMapper.selectByInstIdAndStepId(instId, stepId).stream()
                .map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<Attachment> findByUploaderId(String uploaderId) {
        return attachmentMapper.selectByUploaderId(uploaderId).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public boolean delete(String fileId) {
        return attachmentMapper.updateByFileId(fileId) > 0;
    }

    @Override
    public boolean physicalDelete(String fileId) {
        return delete(fileId);
    }

    @Override
    public Optional<Attachment> findByFileUrl(String fileUrl) {
        return Optional.ofNullable(attachmentMapper.selectByFileUrl(fileUrl)).map(this::toDomain);
    }

    @Override
    public List<Attachment> batchSave(List<Attachment> attachments) {
        return attachments.stream().map(this::save).collect(Collectors.toList());
    }

    @Override
    public long countByInstId(String instId) {
        return attachmentMapper.selectByInstId(instId).size();
    }

    private AttachmentPO toPO(Attachment domain) {
        if (domain == null) {
            return null;
        }
        AttachmentPO po = new AttachmentPO();
        po.setFileId(domain.getFileId());
        po.setInstId(domain.getInstId());
        po.setStepId(domain.getStepId());
        po.setProcId(domain.getProcId());
        po.setItemId(domain.getItemId());
        po.setLoginName(domain.getLoginName());
        po.setUserName(domain.getUserName());
        po.setFileName(domain.getFileName());
        po.setFileUrl(domain.getFileUrl());
        po.setFileSize(domain.getFileSize());
        po.setUploadTime(domain.getUploadTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    private Attachment toDomain(AttachmentPO po) {
        if (po == null) {
            return null;
        }
        return Attachment.builder()
                .id(po.getId())
                .fileId(po.getFileId())
                .instId(po.getInstId())
                .stepId(po.getStepId())
                .procId(po.getProcId())
                .itemId(po.getItemId())
                .loginName(po.getLoginName())
                .userName(po.getUserName())
                .fileName(po.getFileName())
                .fileUrl(po.getFileUrl())
                .fileSize(po.getFileSize())
                .uploadTime(po.getUploadTime())
                .delFlag(po.getDelFlag())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .build();
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return attachmentMapper.deleteByInstId(instId);
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return attachmentMapper.deleteByProcKey(procKey);
    }
}
