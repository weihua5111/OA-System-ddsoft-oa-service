package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.component.ShareStepComponent;
import org.flowengine.workflow.application.component.ShareStepComponent.ShareStepConfigDTO;
import org.flowengine.workflow.domain.model.step.ShareStepConfig;
import org.flowengine.workflow.domain.repository.ShareStepConfigRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 共享步骤服务 - 提供高级共享步骤业务逻辑
 *
 * 功能:
 * - 共享步骤的完整CRUD
 * - 步骤配置导入导出
 * - 批量操作
 * - 统计分析
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ShareStepService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ShareStepService.class);

    private final ShareStepComponent shareStepComponent;
    private final ShareStepConfigRepository shareStepConfigRepository;

    /**
     * 失效策略（P2-1 整改）：本命名空间有两类键——`'detail_' + id` 与 `'public_list'`。
     * 改删按 id 精确失效；会改变公开列表可见性的操作（删除 / 切类型）额外失效 'public_list'；
     * batchDelete 影响 N 个键且循环内为组件调用，保留整命名空间失效。
     */
    private static final String CACHE_NAME = "workflow:sharestep:service";

    /**
     * 保存共享步骤配置
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveShareConfig(ShareStepServiceConfigRequest request) {
        log.info("[共享步骤服务] 保存配置: userId={}, stepName={}, procId={}",
                request.getUserId(), request.getStepName(), request.getProcId());

        ShareStepConfigDTO dto = ShareStepConfigDTO.builder()
                .userId(request.getUserId())
                .userName(request.getUserName())
                .procId(request.getProcId())
                .procName(request.getProcName())
                .stepKey(request.getStepKey())
                .stepName(request.getStepName())
                .stepConfig(request.getStepConfig())
                .shareType(request.getShareType())
                .build();

        return shareStepComponent.saveShareConfig(dto);
    }

    /**
     * 更新共享步骤配置
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id")
    public void updateShareConfig(Long id, ShareStepServiceConfigRequest request) {
        log.info("[共享步骤服务] 更新配置: id={}", id);

        ShareStepConfigDTO dto = ShareStepConfigDTO.builder()
                .id(id)
                .stepName(request.getStepName())
                .stepConfig(request.getStepConfig())
                .shareType(request.getShareType())
                .build();

        shareStepComponent.updateShareConfig(dto);
    }

    /**
     * 删除共享步骤配置
     */
    @Transactional(rollbackFor = Exception.class)
    // 删除同时改变公开列表可见性，需一并失效 'public_list'
    @Caching(evict = {
            @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id"),
            @CacheEvict(value = CACHE_NAME, key = "'public_list'")
    })
    public void deleteShareConfig(Long id, Long userId) {
        log.info("[共享步骤服务] 删除配置: id={}, userId={}", id, userId);
        shareStepComponent.deleteShareConfig(id, userId);
    }

    /**
     * 获取我的共享配置列表
     */
    public List<ShareStepConfig> getMyShareConfigs(Long userId) {
        log.info("[共享步骤服务] 获取我的配置: userId={}", userId);
        return shareStepComponent.getMyShareConfigs(userId);
    }

    /**
     * 获取公开共享配置列表
     */
    @Cacheable(value = CACHE_NAME, key = "'public_list'")
    public List<ShareStepConfig> getPublicShareConfigs() {
        log.info("[共享步骤服务] 获取公开配置列表");
        return shareStepComponent.getPublicShareConfigs();
    }

    /**
     * 获取流程共享配置
     */
    public List<ShareStepConfig> getShareConfigsByProcId(String procId) {
        log.info("[共享步骤服务] 获取流程配置: procId={}", procId);
        return shareStepComponent.getShareConfigsByProcId(procId);
    }

    /**
     * 获取共享配置详情
     */
    @Cacheable(value = CACHE_NAME, key = "'detail_' + #id")
    public ShareStepConfig getShareConfigDetail(Long id) {
        log.info("[共享步骤服务] 获取配置详情: id={}", id);
        return shareStepComponent.getShareConfigDetail(id);
    }

    /**
     * 应用共享配置到目标流程
     */
    public String applyShareConfig(Long shareConfigId, String targetProcId, String targetStepKey) {
        log.info("[共享步骤服务] 应用配置: shareConfigId={}, targetProcId={}, targetStepKey={}",
                shareConfigId, targetProcId, targetStepKey);
        return shareStepComponent.applyShareConfig(shareConfigId, targetProcId, targetStepKey);
    }

    /**
     * 复制共享配置
     */
    @Transactional(rollbackFor = Exception.class)
    public Long copyShareConfig(Long shareConfigId, Long targetUserId, String targetUserName) {
        log.info("[共享步骤服务] 复制配置: shareConfigId={}, targetUserId={}",
                shareConfigId, targetUserId);
        return shareStepComponent.copyShareConfig(shareConfigId, targetUserId, targetUserName);
    }

    /**
     * 批量删除共享配置
     */
    // 批量写：影响 N 个详情键 + 公开列表，保留整命名空间失效
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public int batchDelete(List<Long> ids, Long userId) {
        log.info("[共享步骤服务] 批量删除: ids={}, userId={}", ids, userId);

        int count = 0;
        for (Long id : ids) {
            try {
                shareStepComponent.deleteShareConfig(id, userId);
                count++;
            } catch (Exception e) {
                log.warn("删除共享配置失败: id={}, error={}", id, e.getMessage());
            }
        }

        return count;
    }

    /**
     * 切换共享类型
     */
    @Transactional(rollbackFor = Exception.class)
    // 共享类型切换会改变该配置是否出现在公开列表，两个键都要失效
    @Caching(evict = {
            @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id"),
            @CacheEvict(value = CACHE_NAME, key = "'public_list'")
    })
    public void changeShareType(Long id, Long userId, String newShareType) {
        log.info("[共享步骤服务] 切换共享类型: id={}, newShareType={}", id, newShareType);

        ShareStepConfig config = shareStepConfigRepository.findById(id)
                .orElseThrow(() -> new WorkflowBusinessException("共享配置不存在"));

        if (!config.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("无权修改此共享配置");
        }

        config.setShareType(newShareType);
        config.setUpdateTime(LocalDateTime.now());
        shareStepConfigRepository.update(config);

        log.info("共享类型切换成功: id={}, newShareType={}", id, newShareType);
    }

    /**
     * 导入步骤配置
     */
    @Transactional(rollbackFor = Exception.class)
    public Long importStepConfig(Long userId, String userName, ImportStepConfigRequest request) {
        log.info("[共享步骤服务] 导入配置: userId={}, stepName={}", userId, request.getStepName());

        ShareStepConfig config = new ShareStepConfig();
        config.setUserId(userId);
        config.setUserName(userName);
        config.setProcId(request.getProcId());
        config.setProcName(request.getProcName());
        config.setStepKey(request.getStepKey());
        config.setStepName(request.getStepName());
        config.setStepConfig(request.getStepConfig());
        config.setShareType(request.getShareType());
        config.setCreateTime(LocalDateTime.now());
        config.setDelFlag(0);

        ShareStepConfig saved = shareStepConfigRepository.save(config);
        log.info("步骤配置导入成功: id={}", saved.getId());

        return saved.getId();
    }

    /**
     * 导出步骤配置
     */
    public ShareStepConfig exportStepConfig(Long id) {
        log.info("[共享步骤服务] 导出配置: id={}", id);
        return shareStepConfigRepository.findById(id).orElse(null);
    }

    /**
     * 检查步骤配置是否存在
     */
    public boolean checkStepConfigExists(Long userId, String procId, String stepKey) {
        List<ShareStepConfig> configs = shareStepConfigRepository.findByUserId(userId);
        return configs.stream()
                .anyMatch(c -> procId.equals(c.getProcId()) && stepKey.equals(c.getStepKey()));
    }

    // ==================== 请求DTO ====================

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ShareStepServiceConfigRequest {
        private Long userId;
        private String userName;
        private String procId;
        private String procName;
        private String stepKey;
        private String stepName;
        private String stepConfig;
        private String shareType;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class ImportStepConfigRequest {
        private String procId;
        private String procName;
        private String stepKey;
        private String stepName;
        private String stepConfig;
        private String shareType;
    }
}
