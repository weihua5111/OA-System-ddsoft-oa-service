package org.flowengine.asset.application.service;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 路径 ID 解析。20261219-chenweihua：Controller 只传字符串，
 * 转换错误统一在应用层变成业务异常，避免 NumberFormatException 泄漏成 500。
 */
public final class AssetIds {

    private AssetIds() {
    }

    public static Long parse(String id) {
        if (id == null || id.isBlank()) {
            throw new ServiceException("[ASSET_001] 参数非法：ID 不能为空");
        }
        try {
            return Long.valueOf(id);
        } catch (NumberFormatException e) {
            throw new ServiceException("[ASSET_001] 参数非法：ID 格式错误");
        }
    }

    public static Long parseOptional(String id) {
        return id == null || id.isBlank() ? null : parse(id);
    }
}
