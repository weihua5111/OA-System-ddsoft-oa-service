package org.flowengine.asset.application.dto;

/**
 * 操作上下文。20261219-chenweihua：租户与敏感字段权限在接口层取自登录态，
 * 应用层不依赖 Sa-Token，领域层不感知登录态。
 *
 * @param tenantId  租户 ID，空值按单租户 "0" 处理
 * @param userId    操作人 ID，写审计与事件
 * @param sensitive 是否允许返回金额类字段
 */
public record AssetContext(String tenantId, Long userId, boolean sensitive) {

    public static AssetContext of(String tenantId, Long userId, boolean sensitive) {
        String normalized = tenantId == null || tenantId.isBlank() ? "0" : tenantId;
        return new AssetContext(normalized, userId, sensitive);
    }
}
