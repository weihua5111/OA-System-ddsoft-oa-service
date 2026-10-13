package org.flowengine.workflow.application.component;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.step.ShareStepConfig;
import org.flowengine.workflow.domain.repository.ShareStepConfigRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 共享步骤组件
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ShareStepComponent {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ShareStepComponent.class);

    private final ShareStepConfigRepository shareStepConfigRepository;

    public Long saveShareConfig(ShareStepConfigDTO dto) {
        ShareStepConfig config = new ShareStepConfig();
        config.setUserId(dto.getUserId());
        config.setUserName(dto.getUserName());
        config.setProcId(dto.getProcId());
        config.setProcName(dto.getProcName());
        config.setStepKey(dto.getStepKey());
        config.setStepName(dto.getStepName());
        config.setStepConfig(dto.getStepConfig());
        config.setShareType(dto.getShareType());
        config.setCreateTime(LocalDateTime.now());
        config.setDelFlag(0);

        ShareStepConfig saved = shareStepConfigRepository.save(config);
        log.info("[共享步骤] 保存成功: id={}", saved.getId());

        return saved.getId();
    }

    public void updateShareConfig(ShareStepConfigDTO dto) {
        Optional<ShareStepConfig> existing = shareStepConfigRepository.findById(dto.getId());
        ShareStepConfig config = existing.orElseThrow(() -> new WorkflowBusinessException("共享配置不存在"));

        // 20261013-A0-2 既有语义：只覆盖这四个字段，stepKey/stepName/procId 保持库中原值
        config.setUserName(dto.getUserName());
        config.setStepConfig(dto.getStepConfig());
        config.setShareType(dto.getShareType());
        config.setUpdateTime(LocalDateTime.now());

        shareStepConfigRepository.update(config);
        log.info("[共享步骤] 更新成功: id={}", config.getId());
    }

    public void deleteShareConfig(Long id, Long userId) {
        ShareStepConfig config = shareStepConfigRepository.findById(id)
                .orElseThrow(() -> new WorkflowBusinessException("共享配置不存在"));

        if (!config.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("无权删除他人的共享配置");
        }

        // 20261013-A0-2 软删：delFlag=1 + 整条 update，不是物理 delete
        config.setDelFlag(1);
        config.setUpdateTime(LocalDateTime.now());
        shareStepConfigRepository.update(config);
        log.info("[共享步骤] 删除成功: id={}", id);
    }

    public List<ShareStepConfig> getShareConfigsByProcId(String procId) {
        return shareStepConfigRepository.findByProcId(procId);
    }

    public List<ShareStepConfig> getMyShareConfigs(Long userId) {
        return shareStepConfigRepository.findByUserId(userId);
    }

    public List<ShareStepConfig> getPublicShareConfigs() {
        return shareStepConfigRepository.findPublicConfigs();
    }

    public ShareStepConfig getShareConfigDetail(Long id) {
        // 20261013-A0-2 端口用 Optional 表达"查不到"，此处摊平回 null 保持原返回契约
        return shareStepConfigRepository.findById(id).orElse(null);
    }

    public String applyShareConfig(Long shareConfigId, String targetProcId, String targetStepKey) {
        ShareStepConfig sourceConfig = shareStepConfigRepository.findById(shareConfigId)
                .orElseThrow(() -> new WorkflowBusinessException("Config not found"));

        ShareStepConfig newConfig = new ShareStepConfig();
        newConfig.setUserId(sourceConfig.getUserId());
        newConfig.setUserName(sourceConfig.getUserName());
        newConfig.setProcId(targetProcId);
        newConfig.setProcName(sourceConfig.getProcName());
        newConfig.setStepKey(targetStepKey);
        newConfig.setStepName(sourceConfig.getStepName());
        newConfig.setStepConfig(sourceConfig.getStepConfig());
        newConfig.setShareType(sourceConfig.getShareType());
        newConfig.setSourceConfigId(shareConfigId);
        newConfig.setCreateTime(LocalDateTime.now());
        newConfig.setDelFlag(0);

        shareStepConfigRepository.save(newConfig);
        return "Applied successfully";
    }

    public Long copyShareConfig(Long shareConfigId, Long targetUserId, String targetUserName) {
        ShareStepConfig sourceConfig = shareStepConfigRepository.findById(shareConfigId)
                .orElseThrow(() -> new WorkflowBusinessException("Config not found"));

        ShareStepConfig newConfig = new ShareStepConfig();
        newConfig.setUserId(targetUserId);
        newConfig.setUserName(targetUserName);
        newConfig.setProcId(sourceConfig.getProcId());
        newConfig.setProcName(sourceConfig.getProcName());
        newConfig.setStepKey(sourceConfig.getStepKey());
        newConfig.setStepName(sourceConfig.getStepName());
        newConfig.setStepConfig(sourceConfig.getStepConfig());
        newConfig.setShareType(sourceConfig.getShareType());
        newConfig.setSourceConfigId(shareConfigId);
        newConfig.setCreateTime(LocalDateTime.now());
        newConfig.setDelFlag(0);

        ShareStepConfig saved = shareStepConfigRepository.save(newConfig);
        return saved.getId();
    }

    public ShareStepConfigDTO toDTO(ShareStepConfig config) {
        ShareStepConfigDTO dto = new ShareStepConfigDTO();
        dto.setId(config.getId());
        dto.setUserId(config.getUserId());
        dto.setUserName(config.getUserName());
        dto.setProcId(config.getProcId());
        dto.setProcName(config.getProcName());
        dto.setStepKey(config.getStepKey());
        dto.setStepName(config.getStepName());
        dto.setStepConfig(config.getStepConfig());
        dto.setShareType(config.getShareType());
        return dto;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ShareStepConfigDTO {
        private Long id;
        private Long userId;
        private String userName;
        private String procId;
        private String procName;
        private String stepKey;
        private String stepName;
        private String stepConfig;
        private String shareType;
    }
}
