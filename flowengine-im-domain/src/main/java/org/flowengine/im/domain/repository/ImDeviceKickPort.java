package org.flowengine.im.domain.repository;

import java.util.Map;

/**
 * IM 设备踢出端口（20261209 R6-5 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImDeviceKickService}。
 * 这里只抽应用层实际调用的 1 个方法。
 */
public interface ImDeviceKickPort {

    /**
     * 踢出指定设备的登录态。
     *
     * @return 键值口径与实现类一致的执行结果
     */
    Map<String, Object> kick(String userId, String targetDeviceId, String currentDeviceId);
}
