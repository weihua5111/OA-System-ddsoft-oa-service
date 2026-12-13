package org.flowengine.im.domain.repository;

import java.util.Map;

/**
 * IM 用户在线状态端口（20261212 R6-6 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImUserStatusService}。
 * 这里只抽应用层实际调用、且签名不含框架类型的方法子集；
 * 静态工具 {@code normalize} 于第二十波 im9 连同码表迁至本接口（真源上收），
 * {@code ImUserStatusService.normalize} 改为委托，行为与文案零改动。
 */
public interface ImUserStatusPort {

    /** 对外状态码表（唯一真源，第二十波 im9 自 ImUserStatusService.ALLOWED 平移）。 */
    java.util.Set<String> ALLOWED_STATUSES = java.util.Set.of("online", "busy", "away", "offline");

    /** 更新显式状态（online / busy / away / offline），并广播状态变更。 */
    void updateStatus(String userId, String status);

    /**
     * 查询用户对外展示状态（含隐身与连接级 presence 的收敛口径）。
     *
     * @return 键值口径与实现类一致的状态视图
     */
    Map<String, Object> getUserStatus(String userId);

    /** 状态码归一：空/非法一律回落 "online"（自实现类逐字平移）。 */
    static String normalize(String status) {
        if (status == null || status.isBlank()) return "online";
        String s = status.trim().toLowerCase();
        if (ALLOWED_STATUSES.contains(s)) return s;
        return "online";
    }
}