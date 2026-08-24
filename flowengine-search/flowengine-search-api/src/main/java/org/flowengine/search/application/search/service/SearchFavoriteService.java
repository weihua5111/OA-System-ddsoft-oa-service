package org.flowengine.search.application.search.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.search.infrastructure.search.mapper.FeSearchFavoriteMapper;
import org.flowengine.search.infrastructure.search.persistence.FeSearchFavoritePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 搜索收藏服务
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchFavoriteService {

    private static final int MAX_FAVORITE_SIZE = 100;

    private final FeSearchFavoriteMapper favoriteMapper;
    private final SearchCacheService cacheService;

    /**
     * 获取用户收藏列表
     */
    public List<FeSearchFavoritePO> getUserFavorites(String userId, int limit) {
        if (limit <= 0) {
            limit = MAX_FAVORITE_SIZE;
        }

        String cacheKey = "search:favorite:user:" + userId;
        @SuppressWarnings("unchecked")
        List<FeSearchFavoritePO> cached = cacheService.getFromCache(cacheKey, List.class);
        if (cached != null) {
            return cached;
        }

        List<FeSearchFavoritePO> favorites = favoriteMapper.selectByUserId(userId, limit);
        cacheService.putToCache(cacheKey, favorites, 10);
        return favorites;
    }

    /**
     * 收藏搜索结果
     */
    @Transactional(rollbackFor = Exception.class)
    public FeSearchFavoritePO addFavorite(String userId, String title, String summary,
                                          String sourceModule, String sourceId,
                                          String accessUrl, String tags) {
        FeSearchFavoritePO existing = favoriteMapper.selectBySourceId(userId, sourceId);
        if (existing != null) {
            return existing;
        }

        FeSearchFavoritePO favorite = new FeSearchFavoritePO();
        favorite.setUserId(userId);
        favorite.setTitle(title);
        favorite.setSummary(summary);
        favorite.setSourceModule(sourceModule);
        favorite.setSourceId(sourceId);
        favorite.setAccessUrl(accessUrl);
        favorite.setTags(tags);
        favorite.setCreateTime(LocalDateTime.now());
        favorite.setDelFlag("0");
        favoriteMapper.insert(favorite);
        cacheService.evictFavoriteCache(userId);
        return favorite;
    }

    /**
     * 取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFavorite(String userId, String favoriteId) {
        FeSearchFavoritePO favorite = favoriteMapper.selectById(favoriteId);
        if (favorite != null && userId.equals(favorite.getUserId())) {
            favoriteMapper.deleteById(favoriteId);
            cacheService.evictFavoriteCache(userId);
            return true;
        }
        return false;
    }

    /**
     * 检查是否已收藏
     */
    public boolean isFavorited(String userId, String sourceId) {
        FeSearchFavoritePO existing = favoriteMapper.selectBySourceId(userId, sourceId);
        return existing != null;
    }

    /**
     * 获取用户收藏数量
     */
    public int getUserFavoriteCount(String userId) {
        return favoriteMapper.countByUserId(userId);
    }
}
