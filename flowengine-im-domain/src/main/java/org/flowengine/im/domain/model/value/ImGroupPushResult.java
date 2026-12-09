package org.flowengine.im.domain.model.value;

import java.util.List;

/**
 * 群消息实时推送结果（20261209 R6-4 端口化，从实现类内嵌 record 迁到领域层）。
 *
 * <p>原为 {@code ImRealtimePushService.GroupPushResult}（infrastructure 的内嵌 record），
 * 应用层用它做「在线送达数 + 需写离线队列的成员」的分支判定，catch 兜底时还会自己
 * {@code new} 一个。为让应用层只依赖领域类型，把它原样搬到这里：组件、访问器与
 * {@code offlineCount()} 语义完全不变。
 *
 * @param delivered      本机/集群实时送达人数（不含离线成员）
 * @param offlineUserIds 需要写离线队列的成员 ID
 */
public record ImGroupPushResult(int delivered, List<String> offlineUserIds) {

    /** 需写离线队列的成员数。 */
    public int offlineCount() {
        return offlineUserIds == null ? 0 : offlineUserIds.size();
    }
}
