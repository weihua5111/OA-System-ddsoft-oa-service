package org.flowengine.im.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * IM 多端设备在线登记端口（20261212 R6-6 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImDevicePresenceService}。
 * 这里只抽应用层实际调用、且签名不含框架类型的方法子集；
 * 静态工具 {@code normalizeType} 仍留在实现类（{@code ImDeviceController} 的静态调用暂保留实现类引用）。
 */
public interface ImDevicePresencePort {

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