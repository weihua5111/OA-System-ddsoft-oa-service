package org.flowengine.im.domain.model.value;

import lombok.Getter;

/**
 * IM 配置变更记录（20261212 R6-6 端口化，从实现类内嵌类迁到领域层）。
 *
 * <p>原为 {@code ImDynamicConfigService.ConfigChangeRecord}（infrastructure 的内嵌类），
 * 字段、构造器与访问器原样保留，语义完全不变。
 */
@Getter
public class ImConfigChangeRecord {
    private final long timestamp;
    private final int onlineUsers;
    private final ImUserScale oldScale;
    private final ImUserScale newScale;
    private final String reason;

    public ImConfigChangeRecord(int onlineUsers, ImUserScale oldScale, ImUserScale newScale, String reason) {
        this.timestamp = System.currentTimeMillis();
        this.onlineUsers = onlineUsers;
        this.oldScale = oldScale;
        this.newScale = newScale;
        this.reason = reason;
    }
}