package org.flowengine.home.infrastructure.home.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.home.domain.model.home.view.UserFavoriteSummary;
import org.flowengine.home.domain.repository.UserFavoriteRepository;
import org.flowengine.home.infrastructure.home.mapper.FeUserFavoriteMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户收藏仓储实现（基础设施层）。
 *
 * <p>selectByUserId 直接返回 MyBatis 投影到 {@link UserFavoriteSummary} 的 record 列表；
 * 其他方法封装 MyBatis 返回行数到 {@code boolean}。
 */
@Repository
@RequiredArgsConstructor
public class UserFavoriteRepositoryImpl implements UserFavoriteRepository {

    private final FeUserFavoriteMapper mapper;

    @Override
    public List<UserFavoriteSummary> selectByUserId(String userId, String keyword, int offset, int limit) {
        return mapper.selectFavoritesByUserId(userId, keyword, offset, limit);
    }

    @Override
    public int countByUserId(String userId) {
        return mapper.countByUserId(userId);
    }

    @Override
    public List<String> selectAllIdsByUserId(String userId) {
        return mapper.selectAllIdsByUserId(userId);
    }

    @Override
    public boolean exists(String userId, String favoriteUserId) {
        return mapper.checkFavoriteExists(userId, favoriteUserId) > 0;
    }

    @Override
    public boolean add(String userId, String favoriteUserId, String favoriteUserName, String createBy) {
        return mapper.insertFavorite(userId, favoriteUserId, favoriteUserName, createBy) >= 0;
    }

    @Override
    public boolean remove(String userId, String favoriteUserId) {
        return mapper.deleteFavorite(userId, favoriteUserId) > 0;
    }

    @Override
    public int clearAll(String userId) {
        return mapper.clearFavorite(userId);
    }

    @Override
    public int batchInsert(String userId, List<String> favoriteUserIds, String createBy) {
        if (favoriteUserIds == null || favoriteUserIds.isEmpty()) {
            return 0;
        }
        return mapper.batchInsertFavorite(userId, favoriteUserIds, createBy);
    }
}
