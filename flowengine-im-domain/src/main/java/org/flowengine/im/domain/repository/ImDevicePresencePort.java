package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * IM 多端设备在线登记端口（20261212 R6-6 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImDevicePresenceService}。
 * 这里只抽应用层实际调用、且签名不含框架类型的方法子集；
 * 静态工具 {@code normalizeType} 于第二十波 im9 迁至本接口（真源上收），
 * {@code ImDevicePresenceService.normalizeType} 改为委托，行为零改动。
 */
public interface ImDevicePresencePort {

    /** 设备类型归一码表（自实现类逐字平移：PC/MOBILE/TABLET/WEB，空与未知回落 WEB）。 */
    static String normalizeType(String deviceType) {
        if (deviceType == null || deviceType.isBlank()) return "WEB";
        String t = deviceType.trim().toUpperCase();
        return switch (t) {
            case "PC", "DESKTOP" -> "PC";
            case "MOBILE", "PHONE", "ANDROID", "IOS" -> "MOBILE";
            case "TABLET", "PAD", "IPAD" -> "TABLET";
            case "WEB", "BROWSER" -> "WEB";
            default -> "WEB";
        };
    }

    /** 建连后登记设备元数据（Redis Hash，长 TTL）。 */
    void register(String userId, String deviceId, String deviceType, String deviceName);

    /** 心跳/活跃时续期设备元数据。 */
    void refresh(String userId, String deviceId);

    /** 断开/登出时注销设备；最后一台设备注销后清理整个 key。 */
    void unregister(String userId, String deviceId);

    /**
     * 列出用户当前在线设备（超过在线窗口的视为离线并顺带清理）。
     *
     * @return 设备元数据列表，键值口径与实现类一致
     */
    List<Map<String, Object>> listDevices(String userId);
}