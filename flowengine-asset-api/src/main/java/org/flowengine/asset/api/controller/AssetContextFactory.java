package org.flowengine.asset.api.controller;

import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;

/**
 * 登录态到应用上下文的转换。20261219-chenweihua：只在接口层读 Sa-Token，
 * 应用与领域层不依赖鉴权框架，敏感字段权限在这里一次性判定。
 */
final class AssetContextFactory {

    private AssetContextFactory() {
    }

    static AssetContext current() {
        return AssetContext.of(LoginHelper.getTenantId(), SecurityUtils.getUserId(), SecurityUtils.isAdmin());
    }
}
