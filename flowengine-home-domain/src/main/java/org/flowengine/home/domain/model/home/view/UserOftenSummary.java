package org.flowengine.home.domain.model.home.view;

import java.time.LocalDateTime;

/**
 * 常用联系人视图（领域层：联表投影的 read-model）。
 *
 * <p>对应 {@code FeUserOftenMapper.selectOftenByUserId} 的查询投影；
 * 与 {@link UserFavoriteSummary} 设计意图一致：列表展示是 read-model，
 * 不应反向侵入聚合根，因此使用不可变 record 作为领域契约的一部分。
 */
public record UserOftenSummary(
        Long id,
        String oftenUserId,
        String oftenUserName,
        Integer useCount,
        LocalDateTime lastUseTime,
        String userName,
        String nickName,
        String avatar,
        Long deptId,
        String deptName
) {
}
