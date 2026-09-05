package org.flowengine.workflow.application.workflow.service;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.AttachmentVO;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.AttachmentPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.application.workflow.vo.AttachmentPermissionVO;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.domain.model.attachment.Attachment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 附件和评论服务
 * 
 * @update 2026-09-05 重构为使用AttachmentRepository替代AttachmentMapper
 */
@Service
@RequiredArgsConstructor
public class AttachmentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AttachmentService.class);

    private final AttachmentRepository attachmentRepository;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final InstCCMapper instCCMapper;
    private final IOssUploadService ossUploadService;
    private final AttachmentApplicationService attachmentApplicationService;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 获取实例的附件
     */
    public List<AttachmentVO> getAttachmentsByInstId(String instId) {
        List<Attachment> attachments = attachmentRepository.findByInstId(instId);
        return attachments.stream()
                .map(this::toPO)
                .map(WorkflowPOConverter.INSTANCE::toAttachmentVO)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 获取步骤的附件
     */
    public List<AttachmentVO> getAttachmentsByStepId(String stepId) {
        List<Attachment> attachments = attachmentRepository.findByStepId(stepId);
        return attachments.stream()
                .map(this::toPO)
                .map(WorkflowPOConverter.INSTANCE::toAttachmentVO)
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 上传附件
     */
    @Transactional(rollbackFor = Exception.class)
    public AttachmentVO uploadAttachment(AttachmentPO attachment) {
        log.info("上传附件: instId={}, fileName={}", attachment.getInstId(), attachment.getFileName());
        attachment.setFileId(UUID.randomUUID().toString());
        attachment.setUploadTime(LocalDateTime.now());
        attachment.setDelFlag(0);
        
        Attachment domain = toDomain(attachment);
        Attachment saved = attachmentRepository.save(domain);
        
        return WorkflowPOConverter.INSTANCE.toAttachmentVO(toPO(saved));
    }

    /**
     * 上传附件 - DTO风格参数（Controller迁移专用）
     */
    @Transactional(rollbackFor = Exception.class)
    public AttachmentVO uploadAttachment(String instId, String procId, String stepId,
                                         String fileName, String fileUrl, Long fileSize,
                                         String loginName, String userName) {
        Attachment attachment = Attachment.builder()
                .instId(instId)
                .procId(procId)
                .stepId(stepId)
                .fileName(fileName)
                .fileUrl(fileUrl)
                .fileSize(fileSize)
                .loginName(loginName)
                .userName(userName)
                .fileId(UUID.randomUUID().toString())
                .uploadTime(LocalDateTime.now())
                .delFlag(0)
                .build();
        
        Attachment saved = attachmentRepository.save(attachment);

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, stepId, null,
                    "UPLOAD_ATTACHMENT",
                    loginName, userName,
                    "上传附件：" + fileName,
                    null,
                    null,
                    null,
                    String.format("{\"fileName\":\"%s\",\"fileSize\":%d,\"fileUrl\":\"%s\"}",
                            fileName, fileSize != null ? fileSize : 0, fileUrl));
        } catch (Exception logErr) {
            log.warn("[附件] 操作日志写入失败（不影响上传）: instId={}, err={}", instId, logErr.getMessage());
        }

        return WorkflowPOConverter.INSTANCE.toAttachmentVO(toPO(saved));
    }

    /**
     * 删除附件（软删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAttachment(String fileId) {
        log.info("删除附件: fileId={}", fileId);

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        try {
            Attachment old = attachmentRepository.findByFileId(fileId).orElse(null);
            if (old != null) {
                processOperateLogService.addInstOperateLog(
                        old.getInstId(), old.getStepId(), null,
                        "DELETE_ATTACHMENT",
                        old.getLoginName(), old.getUserName(),
                        "删除附件：" + old.getFileName(),
                        null,
                        null,
                        null,
                        String.format("{\"fileId\":\"%s\",\"fileName\":\"%s\",\"fileUrl\":\"%s\"}",
                                fileId, old.getFileName(), old.getFileUrl()));
            }
        } catch (Exception logErr) {
            log.warn("[附件] 操作日志写入失败（不影响删除）: fileId={}, err={}", fileId, logErr.getMessage());
        }

        attachmentRepository.delete(fileId);
    }

    /**
     * 删除附件（按路径）
     * 前端调用: DELETE /workflow/attachment/by-path?path=xxx
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByPath(String path) {
        log.info("按路径删除附件: path={}", path);
        Attachment attachment = attachmentRepository.findByFileUrl(path).orElse(null);
        if (attachment != null) {
            return attachmentRepository.delete(attachment.getFileId());
        }
        return false;
    }

    /**
     * 删除附件（按实例ID和文件路径）
     * 前端调用: POST /inststep/delAttachByPath
     *
     * @param instId   实例ID
     * @param filePath 文件路径
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAttachmentByPath(String instId, String filePath) {
        log.info("按路径删除附件: instId={}, filePath={}", instId, filePath);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "DELETE_ATTACHMENT",
                    getCurrentLoginId(), getCurrentLoginId(),
                    "删除附件（按路径）：" + (filePath != null && filePath.length() > 50
                            ? filePath.substring(filePath.length() - 50) : filePath),
                    null, null, null,
                    String.format("{\"filePath\":\"%s\"}", filePath != null ? filePath : ""));
        } catch (Exception logErr) {
            log.warn("[附件] 操作日志写入失败（不影响删除）: instId={}, err={}", instId, logErr.getMessage());
        }

        // 1. 验证实例ID和文件路径
        if (filePath == null || filePath.isEmpty()) {
            log.warn("文件路径为空");
            return false;
        }

        // 2. 查询附件记录
        Attachment attachment = attachmentRepository.findByFileUrl(filePath).orElse(null);
        if (attachment == null) {
            log.warn("附件记录不存在: filePath={}", filePath);
            // 文件可能存在但记录不存在，仍然尝试删除
            return attachmentApplicationService.deleteAttachmentByPath(filePath);
        }

        // 3. 验证实例ID匹配（如果提供了）
        if (instId != null && !instId.isEmpty() && !instId.equals(attachment.getInstId())) {
            log.warn("实例ID不匹配: instId={}, attachment.instId={}", instId, attachment.getInstId());
            return false;
        }

        // 4. 删除OSS文件
        boolean deleted = attachmentApplicationService.deleteAttachmentByPath(filePath);
        if (deleted) {
            // 5. 软删除附件记录
            attachmentRepository.delete(attachment.getFileId());
            log.info("附件删除成功: id={}, filePath={}", attachment.getId(), filePath);
        }

        return deleted;
    }

    /**
     * 获取附件详情
     */
    public AttachmentVO getAttachmentById(Long id) {
        return attachmentRepository.findById(id)
                .map(att -> WorkflowPOConverter.INSTANCE.toAttachmentVO(toPO(att)))
                .orElse(null);
    }

    /**
     * 获取附件详情（按fileId）
     */
    public AttachmentVO getAttachmentByFileId(String fileId) {
        return attachmentRepository.findByFileId(fileId)
                .map(att -> WorkflowPOConverter.INSTANCE.toAttachmentVO(toPO(att)))
                .orElse(null);
    }

    /**
     * 获取附件文件URL（内部使用，不返回VO）
     */
    public String getAttachmentFileUrl(String fileId) {
        return attachmentRepository.findByFileId(fileId)
                .map(Attachment::getFileUrl)
                .orElse(null);
    }

    /**
     * 获取附件权限
     * 根据附件关联的流程实例，判断当前用户是否为发起人/办理人/抄送人
     *
     * @param fileId 附件ID（file_id字段）
     * @return 附件权限VO
     */
    public AttachmentPermissionVO getPermission(String fileId) {
        // 1. 校验登录状态
        StpUtil.checkLogin();

        // 2. 查询附件
        Attachment attachment = attachmentRepository.findByFileId(fileId).orElse(null);
        if (attachment == null) {
            log.warn("附件不存在: fileId={}", fileId);
            return AttachmentPermissionVO.none(null);
        }

        // 3. 获取当前用户ID
        String currentUserId = StpUtil.getLoginIdAsString();
        Long attachmentId = attachment.getId();

        // 4. 判断权限
        boolean isInitiator = false;
        boolean isHandler = false;
        boolean isCcUser = false;
        boolean isUploader = false;

        String instId = attachment.getInstId();
        String loginName = attachment.getLoginName();

        // 4.1 判断是否为上传者
        isUploader = currentUserId.equals(loginName);

        // 4.2 查询流程实例，判断是否为发起人
        if (instId != null) {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo != null) {
                isInitiator = currentUserId.equals(instInfo.getStarter());
            }

            // 4.3 判断是否为办理人（查询步骤记录）
            List<InstStepPO> steps = instStepMapper.selectByInstId(instId);
            for (InstStepPO step : steps) {
                if (currentUserId.equals(step.getDealUser())) {
                    isHandler = true;
                    break;
                }
            }

            // 4.4 判断是否为抄送人
            List<InstCCPO> ccList = instCCMapper.selectByInstIdAndUserId(instId, currentUserId);
            isCcUser = ccList != null && !ccList.isEmpty();
        }

        // 5. 计算权限
        // 读权限：发起人、办理人、抄送人、上传者 都有读权限
        boolean canRead = isInitiator || isHandler || isCcUser || isUploader;
        // 写权限：发起人、办理人、上传者 有写权限
        boolean canWrite = isInitiator || isHandler || isUploader;
        // 删权限：发起人、上传者有删除权限
        boolean canDelete = isInitiator || isUploader;

        log.debug("附件权限判断: fileId={}, currentUser={}, isInitiator={}, isHandler={}, isCcUser={}, isUploader={}",
                fileId, currentUserId, isInitiator, isHandler, isCcUser, isUploader);

        return new AttachmentPermissionVO(
                attachmentId,
                canRead,
                canWrite,
                canDelete,
                isHandler,
                isCcUser,
                isUploader
        );
    }

    private String getCurrentLoginId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "unknown";
        }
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
    
    private AttachmentPO toPO(Attachment domain) {
        if (domain == null) {
            return null;
        }
        AttachmentPO po = new AttachmentPO();
        po.setId(domain.getId());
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
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }
}
