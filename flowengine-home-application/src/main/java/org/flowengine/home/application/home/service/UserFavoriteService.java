package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.mapper.FeUserFavoriteMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户收藏服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserFavoriteService {

    private static final int MAX_FAVORITES = 100;

    private final FeUserFavoriteMapper favoriteMapper;

    public Map<String, Object> getFavorites(String userId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = favoriteMapper.selectFavoritesByUserId(userId, keyword, offset, pageSize);
        int total = favoriteMapper.countByUserId(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean addFavorite(String userId, String favoriteUserId, String favoriteUserName, String createBy) {
        int exists = favoriteMapper.checkFavoriteExists(userId, favoriteUserId);
        if (exists > 0) {
            return true;
        }
        int total = favoriteMapper.countByUserId(userId);
        if (total >= MAX_FAVORITES) {
            return false;
        }
        return favoriteMapper.insertFavorite(userId, favoriteUserId, favoriteUserName, createBy) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean removeFavorite(String userId, String favoriteUserId) {
        return favoriteMapper.deleteFavorite(userId, favoriteUserId) > 0;
    }

    public boolean isFavorite(String userId, String favoriteUserId) {
        return favoriteMapper.checkFavoriteExists(userId, favoriteUserId) > 0;
    }

    public int getFavoriteCount(String userId) {
        return favoriteMapper.countByUserId(userId);
    }
}
