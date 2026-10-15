package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.OssUploadGateway;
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
    private final OssUploadGateway ossUploadGateway;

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
                    ossUploadGateway.delete(relativePath);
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
            // 1. 从路径提取相对路径，并将删除范围限制在流程附件专用目录。
            String relativePath = extractRelativePath(filePath);
            if (!isWorkflowAttachmentKey(relativePath)) {
                log.warn("拒绝删除非流程附件目录或格式无效的对象路径");
                return false;
            }

            // 2. 必须存在服务端附件记录；不能仅凭客户端传入的路径删除 OSS 对象。
            Attachment attachment = attachmentRepository.findByFileUrl(filePath).orElse(null);
            if (attachment == null) {
                log.warn("附件记录不存在，拒绝删除 OSS 对象");
                return false;
            }

            // 3. 删除OSS文件
            boolean deleted = ossUploadGateway.delete(relativePath);
            if (deleted) {
                log.info("OSS文件删除成功: path={}", relativePath);
            } else {
                log.warn("OSS文件不存在或删除失败: path={}", relativePath);
            }

            // 4. 附件记录软删除。
            //    走到这里 attachment 必然非空（第 2 步已判空返回），原先的 `if (attachment != null)`
            //    是永真分支，纯噪声，去掉。
            attachmentRepository.delete(attachment.getFileId());
            log.info("附件记录删除成功: id={}", attachment.getId());

            // 返回值以「OSS 对象是否真的被删除」为准。
            // 修复前无论 OSS 删除成功与否都返回 true：对象不存在时调用方会误以为文件已清掉，
            // 上层 AttachmentService.deleteAttachmentByPath 也据此去软删记录并给用户报「删除成功」，
            // 但 OSS 上的文件其实还在——残留文件既占空间又可能被后续同名路径复用。
            return deleted;
        } catch (Exception e) {
            log.error("按路径删除附件失败: filePath={}, error={}", filePath, e.getMessage(), e);
            return false;
        }
    }

    /**
     * 只允许流程附件命名空间内的规范对象 key，并拒绝路径穿越片段。
     */
    private boolean isWorkflowAttachmentKey(String relativePath) {
        if (relativePath == null || !relativePath.startsWith("workflow/attachment/")
                || relativePath.contains("\\")) {
            return false;
        }
        for (String segment : relativePath.split("/", -1)) {
            if (segment.isBlank() || ".".equals(segment) || "..".equals(segment)) {
                return false;
            }
        }
        return true;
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
                return fileUrl.substring(fileUrl.indexOf("/files/") + 7);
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
