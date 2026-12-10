package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.vo.AttachmentVO;
import org.flowengine.workflow.domain.gateway.OssUploadGateway;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程附件应用服务
 * 委托已有 AttachmentService / OSS 完成持久化与删除，避免伪造数据。
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 *
 */
@Service
@RequiredArgsConstructor
public class ProcessAttachmentApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessAttachmentApplicationService.class);

    private final AttachmentService attachmentService;
    private final OssUploadGateway ossUploadGateway;

    /**
     * 获取附件列表（优先按步骤，其次按实例）
     */
    public List<Map<String, Object>> getAttachments(String instanceId, String stepId) {
        log.debug("获取附件列表: instanceId={}, stepId={}", instanceId, stepId);
        List<AttachmentVO> list;
        if (stepId != null && !stepId.isBlank()) {
            list = attachmentService.getAttachmentsByStepId(stepId);
        } else if (instanceId != null && !instanceId.isBlank()) {
            list = attachmentService.getAttachmentsByInstId(instanceId);
        } else {
            return List.of();
        }
        return list.stream().map(this::toMap).collect(Collectors.toList());
    }

    /**
     * 上传附件：先落 OSS，再写入 fe_wf_attachment
     *
     * 此处不再标注 @Transactional：OSS 上传与文件读取属不可回滚的远程/网络IO，
     * 放在事务里只会把数据库连接占用到上传结束为止。数据库写入由 AttachmentService
     * 自身的 @Transactional 保证原子性，去掉外层事务不会改变一致性语义。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    public Map<String, Object> uploadAttachment(MultipartFile file, String instanceId, String stepId, String userId) {
        if (file == null || file.isEmpty()) {
            throw new WorkflowBusinessException("上传文件不能为空");
        }
        if (instanceId == null || instanceId.isBlank()) {
            throw new WorkflowBusinessException("实例ID不能为空");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || originalName.isBlank()) {
            originalName = "unnamed";
        }
        log.info("上传附件: instanceId={}, stepId={}, userId={}, fileName={}",
                instanceId, stepId, userId, originalName);

        try {
            String path = "workflow/attachment/" + instanceId;
            String fileUrl = ossUploadGateway.upload(file.getBytes(), path, originalName);
            AttachmentVO saved = attachmentService.uploadAttachment(
                    instanceId,
                    null,
                    stepId != null ? stepId : "",
                    originalName,
                    fileUrl,
                    file.getSize(),
                    userId,
                    userId);
            return toMap(saved);
        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                throw wbe;
            } else {
                log.error("上传附件失败: instanceId={}, fileName={}", instanceId, originalName, e);
                throw new WorkflowBusinessException("上传附件失败: " + e.getMessage(), e);
            }
        }
    }

    /**
     * 按附件 fileId 删除
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAttachment(String attachmentId, String userId) {
        log.info("删除附件: attachmentId={}, userId={}", attachmentId, userId);
        if (attachmentId == null || attachmentId.isBlank()) {
            throw new WorkflowBusinessException("附件ID不能为空");
        }
        attachmentService.deleteAttachment(attachmentId);
    }

    /**
     * 按路径删除附件
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAttachmentByPath(String instId, String filePath, String userId) {
        log.info("按路径删除附件: instId={}, filePath={}, userId={}", instId, filePath, userId);
        if (filePath == null || filePath.isBlank()) {
            throw new WorkflowBusinessException("文件路径不能为空");
        }
        boolean ok = attachmentService.deleteAttachmentByPath(instId, filePath);
        if (!ok) {
            throw new WorkflowBusinessException("删除附件失败");
        }
    }

    private Map<String, Object> toMap(AttachmentVO vo) {
        Map<String, Object> map = new HashMap<>(12);
        if (vo == null) {
            return map;
        }
        map.put("attachmentId", vo.getAttachmentId());
        map.put("fileId", vo.getAttachmentId());
        map.put("id", vo.getId());
        map.put("instId", vo.getInstId());
        map.put("stepId", vo.getStepId());
        map.put("fileName", vo.getFileName());
        map.put("fileSize", vo.getFileSize());
        map.put("fileUrl", vo.getFileUrl());
        map.put("uploadTime", vo.getUploadTime());
        map.put("uploadUser", vo.getLoginName());
        map.put("userName", vo.getUserName());
        return map;
    }
}
