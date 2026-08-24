package org.flowengine.workflow.application.component;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.ShareStepConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ShareStepConfigPO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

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

    private final ShareStepConfigMapper shareStepConfigMapper;

    public Long saveShareConfig(ShareStepConfigDTO dto) {
        ShareStepConfigPO po = new ShareStepConfigPO();
        po.setUserId(dto.getUserId());
        po.setUserName(dto.getUserName());
        po.setProcId(dto.getProcId());
        po.setProcName(dto.getProcName());
        po.setStepKey(dto.getStepKey());
        po.setStepName(dto.getStepName());
        po.setStepConfig(dto.getStepConfig());
        po.setShareType(dto.getShareType());
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag(0);

        shareStepConfigMapper.insert(po);
        log.info("[共享步骤] 保存成功: id={}", po.getId());

        return po.getId();
    }

    public void updateShareConfig(ShareStepConfigDTO dto) {
        ShareStepConfigPO po = shareStepConfigMapper.selectById(dto.getId());
        if (po == null) {
            throw new WorkflowBusinessException("共享配置不存在");
        }

        po.setUserName(dto.getUserName());
        po.setStepConfig(dto.getStepConfig());
        po.setShareType(dto.getShareType());
        po.setUpdateTime(LocalDateTime.now());

        shareStepConfigMapper.updateById(po);
        log.info("[共享步骤] 更新成功: id={}", po.getId());
    }

    public void deleteShareConfig(Long id, Long userId) {
        ShareStepConfigPO po = shareStepConfigMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("共享配置不存在");
        }

        if (!po.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("无权删除他人的共享配置");
        }

        po.setDelFlag(1);
        po.setUpdateTime(LocalDateTime.now());
        shareStepConfigMapper.updateById(po);
        log.info("[共享步骤] 删除成功: id={}", id);
    }

    public List<ShareStepConfigPO> getShareConfigsByProcId(String procId) {
        return shareStepConfigMapper.selectByProcId(procId);
    }

    public List<ShareStepConfigPO> getMyShareConfigs(Long userId) {
        return shareStepConfigMapper.selectByUserId(userId);
    }

    public List<ShareStepConfigPO> getPublicShareConfigs() {
        return shareStepConfigMapper.selectPublicConfigs();
    }

    public ShareStepConfigPO getShareConfigDetail(Long id) {
        return shareStepConfigMapper.selectById(id);
    }

    public String applyShareConfig(Long shareConfigId, String targetProcId, String targetStepKey) {
        ShareStepConfigPO sourceConfig = shareStepConfigMapper.selectById(shareConfigId);
        if (sourceConfig == null) {
            throw new WorkflowBusinessException("Config not found");
        }

        ShareStepConfigPO newConfig = new ShareStepConfigPO();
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

        shareStepConfigMapper.insert(newConfig);
        return "Applied successfully";
    }

    public Long copyShareConfig(Long shareConfigId, Long targetUserId, String targetUserName) {
        ShareStepConfigPO sourceConfig = shareStepConfigMapper.selectById(shareConfigId);
        if (sourceConfig == null) {
            throw new WorkflowBusinessException("Config not found");
        }

        ShareStepConfigPO newConfig = new ShareStepConfigPO();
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

        shareStepConfigMapper.insert(newConfig);
        return newConfig.getId();
    }

    public ShareStepConfigDTO toDTO(ShareStepConfigPO po) {
        ShareStepConfigDTO dto = new ShareStepConfigDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setUserName(po.getUserName());
        dto.setProcId(po.getProcId());
        dto.setProcName(po.getProcName());
        dto.setStepKey(po.getStepKey());
        dto.setStepName(po.getStepName());
        dto.setStepConfig(po.getStepConfig());
        dto.setShareType(po.getShareType());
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
