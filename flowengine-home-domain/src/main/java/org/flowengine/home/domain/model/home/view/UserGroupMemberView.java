package org.flowengine.home.domain.model.home.view;

import java.time.LocalDateTime;

/**
 * 分组成员视图（领域层：联表投影的 read-model）。
 *
 * <p>对应 {@code FeUserGroupUserMapper.selectUsersByGroupId} 的查询投影；
 * 与 {@link UserFavoriteSummary} 设计意图一致：read-model 与聚合根解耦。
 */
public record UserGroupMemberView(
        String userId,
        String userName,
        String nickName,
        String avatar,
        Long deptId,
        String deptName,
        LocalDateTime createTime
) {
}
