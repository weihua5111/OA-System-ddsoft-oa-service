package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.flowengine.workflow.infrastructure.workflow.persistence.AttachmentPO;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.domain.model.attachment.Attachment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 附件应用服务 - 兼容oa-jees…系统接口
 * 
 * @update 2026-09-05 重构为使用AttachmentRepository替代AttachmentMapper
 */
@Service
@RequiredArgsConstructor
public class AttachmentApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AttachmentApplicationService.class);

    private final AttachmentRepository attachmentRepository;
    private final IOssUploadService ossUploadService;

    /**
     * 删除附件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAttachment(Long attachmentId) {
        log.info("删除附件: attachmentId={}", attachmentId);

        try {
            // 1. 查询附件信息
            Attachment attachment = attachmentRepository.findById(attachmentId).orElse(null);
            if (attachment == null) {
                log.warn("附件不存在: attachmentId={}", attachmentId);
                return false;
            }

            // 2. 删除OSS文件
            if (attachment.getFileUrl() != null && !attachment.getFileUrl().isEmpty()) {
                String relativePath = extractRelativePath(attachment.getFileUrl());
                if (relativePath != null) {
                    ossUploadService.delete(relativePath);
                }
            }

            // 3. 软删除附件记录
            attachmentRepository.delete(attachment.getFileId());

            log.info("删除附件成功: attachmentId={}", attachmentId);
            return true;
        } catch (Exception e) {
            log.error("删除附件失败: attachmentId={}, error={}", attachmentId, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 按路径删除附件
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAttachmentByPath(String filePath) {
        log.info("按路径删除附件: filePath={}", filePath);

        try {
            // 1. 从路径提取相对路径
            String relativePath = extractRelativePath(filePath);
            if (relativePath == null) {
                log.warn("无效的文件路径: filePath={}", filePath);
                return false;
            }

            // 2. 查询附件记录
            Attachment attachment = attachmentRepository.findByFileUrl(filePath).orElse(null);
            if (attachment == null) {
                log.warn("附件记录不存在: filePath={}", filePath);
                // 文件可能存在但记录不存在，仍然尝试删除
            }

            // 3. 删除OSS文件
            boolean deleted = ossUploadService.delete(relativePath);
            if (deleted) {
                log.info("OSS文件删除成功: path={}", relativePath);
            } else {
                log.warn("OSS文件不存在或删除失败: path={}", relativePath);
            }

            // 4. 如果有附件记录，软删除
            if (attachment != null) {
                attachmentRepository.delete(attachment.getFileId());
                log.info("附件记录删除成功: id={}", attachment.getId());
            }

            return true;
        } catch (Exception e) {
            log.error("按路径删除附件失败: filePath={}, error={}", filePath, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 从完整URL提取相对路径
     */
    private String extractRelativePath(String fileUrl) {
        if (fileUrl == null || fileUrl.isEmpty()) {
            return null;
        }

        // 移除域名部分，只保留路径
        // 例如: http://localhost:9000/files/workflow/attachment/xxx.jpg -> workflow/attachment/xxx.jpg
        try {
            if (fileUrl.contains("/files/")) {
                return fileUrl.substring(fileUrl.indexOf("/files/") + 8);
            } else if (fileUrl.startsWith("/")) {
                return fileUrl.substring(1);
            }
            return fileUrl;
        } catch (Exception e) {
            log.error("提取相对路径失败: fileUrl={}", fileUrl, e);
            return null;
        }
    }
}
