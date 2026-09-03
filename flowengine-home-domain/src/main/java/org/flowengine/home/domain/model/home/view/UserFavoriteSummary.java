package org.flowengine.home.domain.model.home.view;

import java.time.LocalDateTime;

/**
 * 用户收藏视图（领域层：联表投影的 read-model）。
 *
 * <p>对应 {@code FeUserFavoriteMapper.selectFavoritesByUserId} 的查询投影；
 * 不被映射到任何聚合根，因为它本身是"用户列表 + 收藏标记"这种纯展示语义，
 * 强行包装进聚合根会引入不必要的耦合。
 *
 * <p>作为不可变 record 暴露，调用方无需判空或复制，对应 MyBatis 全参数构造器 binding。
 */
public record UserFavoriteSummary(
        Long id,
        String favoriteUserId,
        String favoriteUserName,
        String userName,
        String nickName,
        String avatar,
        Long deptId,
        String deptName,
        LocalDateTime createTime
) {
}
