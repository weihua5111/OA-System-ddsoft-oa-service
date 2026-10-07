package org.flowengine.reservation.domain.valueobject;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/**
 * 派单候选受约人。
 * 20261007-chenweihua：{@code DispatchEngine} 的输入与输出都用它，
 * 字段刻意带上「为什么选他」的原始依据（标签命中数、在途量、距离、评分），
 * 而不是只给一个排好序的 id——工作台要显示命中原因，派单记录要存 hit_trace，
 * 二者都必须能解释「为什么是他」。
 */
@Getter
@Builder
public final class ResourceCandidate {

    private final Long resourceId;
    private final Long userId;
    private final String resourceName;
    private final Long deptId;

    /** 资源能力标签 */
    private final List<String> tags;

    /** 当前在途单量（已受理未完成） */
    private final int inFlightCount;

    /** 历史评分，无数据时为 0 */
    private final double score;

    /** 距离服务地点公里数，无地理信息时为 -1 */
    private final double distanceKm;

    /** 命中说明，如「能力匹配（3 项）/ 负载最低」 */
    private String matchReason;

    /** 命中的标签数量，能力匹配排序用 */
    private int matchedTagCount;

    public void describe(String reason) {
        this.matchReason = reason;
    }

    public void countMatchedTags(int count) {
        this.matchedTagCount = count;
    }
}
