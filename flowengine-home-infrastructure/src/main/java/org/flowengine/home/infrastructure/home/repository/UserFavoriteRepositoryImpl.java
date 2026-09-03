package org.flowengine.home.infrastructure.home.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.home.domain.repository.UserFavoriteRepository;
import org.flowengine.home.infrastructure.home.mapper.FeUserFavoriteMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 用户收藏仓储实现（基础设施层）。
 *
 * <p>selectByUserId 直接透传 SQL 投影结果（{@code Map<String,Object>}），
 * 其他方法封装 MyBatis 返回行数到 {@code boolean}。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Repository
@RequiredArgsConstructor
public class UserFavoriteRepositoryImpl implements UserFavoriteRepository {

    private final FeUserFavoriteMapper mapper;

    @Override
    public List<Map<String, Object>> selectByUserId(String userId, String keyword, int offset, int limit) {
        return mapper.selectFavoritesByUserId(userId, keyword, offset, limit);
    }

    @Override
    public int countByUserId(String userId) {
        return mapper.countByUserId(userId);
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
}
