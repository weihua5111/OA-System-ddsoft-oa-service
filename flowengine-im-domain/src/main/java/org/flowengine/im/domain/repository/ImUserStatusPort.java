package org.flowengine.im.domain.repository;

import java.util.Map;

/**
 * IM 用户在线状态端口（20261212 R6-6 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImUserStatusService}。
 * 这里只抽应用层实际调用、且签名不含框架类型的方法子集；
 * 静态工具 {@code normalize} 仍留在实现类（{@code ImStatusController} 的静态调用暂保留实现类引用）。
 */
public interface ImUserStatusPort {

    /** 更新显式状态（online / busy / away / offline），并广播状态变更。 */
    void updateStatus(String userId, String status);

    /**
     * 查询用户对外展示状态（含隐身与连接级 presence 的收敛口径）。
     *
     * @return 键值口径与实现类一致的状态视图
     */
    Map<String, Object> getUserStatus(String userId);
}