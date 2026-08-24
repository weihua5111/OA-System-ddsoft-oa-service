package org.flowengine.workflow.infrastructure.service;

import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.AttachmentPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 附件权限基础设施服务
 * 负责附件权限的数据查询与评估，实现类属于 Infrastructure 层。
 * 返回 domain 层定义的 {@link AttachmentPermission} 值对象。
 * 移动自原 domain.service.AttachmentPermissionDomainService。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
public class AttachmentPermissionInfraService {

    private static final Logger log = LoggerFactory.getLogger(AttachmentPermissionInfraService.class);

    private final ProcessInstanceRepository processInstanceRepository;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final InstCCMapper instCCMapper;

    public AttachmentPermissionInfraService(ProcessInstanceRepository processInstanceRepository,
                                            InstInfoMapper instInfoMapper,
                                            InstStepMapper instStepMapper,
                                            InstCCMapper instCCMapper) {
        this.processInstanceRepository = processInstanceRepository;
        this.instInfoMapper = instInfoMapper;
        this.instStepMapper = instStepMapper;
        this.instCCMapper = instCCMapper;
    }

    /**
     * 权限角色枚举
     */
    public enum ParticipantRole {
        INITIATOR,
        HANDLER,
        CC_USER,
        UPLOADER,
        NONE
    }

    /**
     * 附件权限值对象（domain 层定义）
     */
    public record AttachmentPermission(
            Long fileId,
            boolean canRead,
            boolean canWrite,
            boolean canDelete,
            ParticipantRole role,
            String roleDescription
    ) {
        public static AttachmentPermission none(Long fileId) {
            return new AttachmentPermission(fileId, false, false, false, ParticipantRole.NONE, "无权限");
        }

        public static AttachmentPermission all(Long fileId) {
            return new AttachmentPermission(fileId, true, true, true, ParticipantRole.INITIATOR, "完全权限");
        }
    }

    public AttachmentPermission evaluatePermission(AttachmentPO attachment, String currentUserId) {
        log.debug("评估附件权限: fileId={}, currentUser={}",
                attachment != null ? attachment.getFileId() : null, currentUserId);

        if (attachment == null || currentUserId == null) {
            return AttachmentPermission.none(null);
        }

        Long fileId = attachment.getId();
        String instId = attachment.getInstId();
        String loginName = attachment.getLoginName();

        boolean isUploader = currentUserId.equals(loginName);

        boolean isInitiator = false;
        boolean isHandler = false;
        boolean isCcUser = false;

        if (instId != null && !instId.isBlank()) {
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo != null) {
                isInitiator = currentUserId.equals(instInfo.getStarter());
            }

            List<InstStepPO> steps = instStepMapper.selectByInstId(instId);
            for (InstStepPO step : steps) {
                if (currentUserId.equals(step.getDealUser())) {
                    isHandler = true;
                    break;
                }
            }

            List<InstCCPO> ccList = instCCMapper.selectByInstIdAndUserId(instId, currentUserId);
            isCcUser = ccList != null && !ccList.isEmpty();
        }

        boolean canRead = isInitiator || isHandler || isCcUser || isUploader;
        boolean canWrite = isInitiator || isHandler || isUploader;
        boolean canDelete = isInitiator || isUploader;

        ParticipantRole role;
        String roleDescription;
        if (isInitiator) {
            role = ParticipantRole.INITIATOR;
            roleDescription = "流程发起人";
        } else if (isHandler) {
            role = ParticipantRole.HANDLER;
            roleDescription = "流程办理人";
        } else if (isCcUser) {
            role = ParticipantRole.CC_USER;
            roleDescription = "抄送人";
        } else if (isUploader) {
            role = ParticipantRole.UPLOADER;
            roleDescription = "上传人";
        } else {
            role = ParticipantRole.NONE;
            roleDescription = "无权限";
        }

        log.debug("附件权限评估结果: fileId={}, canRead={}, canWrite={}, canDelete={}, role={}",
                fileId, canRead, canWrite, canDelete, role);

        return new AttachmentPermission(fileId, canRead, canWrite, canDelete, role, roleDescription);
    }

    public boolean canRead(AttachmentPO attachment, String currentUserId) {
        AttachmentPermission permission = evaluatePermission(attachment, currentUserId);
        return permission.canRead();
    }

    public boolean canDelete(AttachmentPO attachment, String currentUserId) {
        AttachmentPermission permission = evaluatePermission(attachment, currentUserId);
        return permission.canDelete();
    }

    public List<AttachmentPermission> batchEvaluatePermission(List<AttachmentPO> attachments, String currentUserId) {
        return attachments.stream()
                .map(attachment -> evaluatePermission(attachment, currentUserId))
                .toList();
    }
}
