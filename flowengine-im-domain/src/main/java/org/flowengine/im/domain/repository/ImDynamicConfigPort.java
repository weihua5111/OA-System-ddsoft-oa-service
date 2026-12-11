package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.value.ImConfigChangeRecord;
import org.flowengine.im.domain.model.value.ImDynamicConfig;
import org.flowengine.im.domain.model.value.ImUserScale;

import java.util.Map;

/**
 * IM 动态配置端口（20261212 R6-6 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImDynamicConfigService}。
 * 方法集取 {@code ImDynamicConfigController} 实际调用的最小子集；
 * 原内嵌类型 {@code UserScale} / {@code DynamicConfig} / {@code ConfigChangeRecord}
 * 原样搬到领域层（{@link ImUserScale} / {@link ImDynamicConfig} / {@link ImConfigChangeRecord}），
 * 组件、访问器与附加方法不变。
 */
public interface ImDynamicConfigPort {

    /** 更新在线用户数并按阶梯自动调整配置。返回是否发生了配置变更。 */
    boolean updateOnlineUsers(int onlineUsers, String reason);

    /** 手动设置配置规模。 */
    void manualSetScale(ImUserScale scale, String reason);

    /** 当前配置（已生效字段 + advisory 建议值）。 */
    ImDynamicConfig getCurrentConfig();

    /** 当前在线用户数。 */
    int getCurrentOnlineUsers();

    /** 当前用户规模档位。 */
    ImUserScale getCurrentScale();

    /** 配置变更次数。 */
    long getConfigChangeCount();

    /** 配置变更历史（最近 10 次，副本）。 */
    Map<Long, ImConfigChangeRecord> getChangeHistory();

    /** 配置统计（区分已生效字段与 advisory），键值口径与实现类一致。 */
    Map<String, Object> getStats();

    /** 所有配置阶梯对比表，键值口径与实现类一致。 */
    Map<String, Object> getTierComparison();

    /** 重置为默认（微小规模）配置。 */
    void resetToDefault();
}