package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImBlacklistService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.domain.repository.ImUserBlacklistRepository;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.stereotype.Service;

/**
 * IM 用户黑名单应用服务实现。
 * <p>所有归属关系一律取登录态，不接受前端传入的「我的ID」，避免越权拉黑他人关系。
 * 20261206-chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImBlacklistServiceImpl implements ImBlacklistService {

    private final ImUserBlacklistRepository blacklistRepository;
    private final ImSecurityUtil securityUtil;

    @Override
    public void add(String targetUserId) {
        String userId = currentUserId();
        String target = normalizeTarget(targetUserId);
        if (userId.equals(target)) {
            throw new ServiceException("不能拉黑自己");
        }
        // Repository 内部用 ON CONFLICT DO NOTHING，重复拉黑不会报错
        blacklistRepository.add(userId, target, TenantHelper.getTenantIdOrDefault());
        log.info("[Blacklist] 拉黑成功: userId={}, targetUserId={}", userId, target);
    }

    @Override
    public void remove(String targetUserId) {
        String userId = currentUserId();
        blacklistRepository.remove(userId, normalizeTarget(targetUserId));
        log.info("[Blacklist] 解除拉黑: userId={}, targetUserId={}", userId, targetUserId);
    }

    @Override
    public boolean isBlocked(String targetUserId) {
        String userId = currentUserId();
        if (targetUserId == null || targetUserId.isBlank()) {
            return false;
        }
        String target = targetUserId.trim();
        if (userId.equals(target)) {
            return false;
        }
        return blacklistRepository.exists(userId, target);
    }

    /**
     * 目标用户ID必填：空值会拼成 (user_id, '') 的黑名单，既无意义又会污染数据。
     */
    private String normalizeTarget(String targetUserId) {
        if (targetUserId == null || targetUserId.isBlank()) {
            throw new ServiceException("请选择要操作的用户");
        }
        return targetUserId.trim();
    }

    /**
     * 登录态取当前用户ID；未登录直接拒绝，避免把操作记到空账号上。
     */
    private String currentUserId() {
        Long userId;
        try {
            userId = securityUtil.getCurrentUserId();
        } catch (Exception e) {
            throw new ServiceException("用户未登录");
        }
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        return String.valueOf(userId);
    }
}
