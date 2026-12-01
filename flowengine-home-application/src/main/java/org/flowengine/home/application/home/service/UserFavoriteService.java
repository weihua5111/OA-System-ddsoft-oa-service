package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.view.UserFavoriteSummary;
import org.flowengine.home.domain.repository.UserFavoriteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户收藏服务（应用层）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserFavoriteService {

    /** 单用户收藏上限 */
    private static final int MAX_FAVORITES = 100;

    private final UserFavoriteRepository favoriteRepository;

    /** 分页获取收藏视图（联表 sys_user/sys_dept） */
    public Map<String, Object> getFavorites(String userId, String keyword, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<UserFavoriteSummary> list = favoriteRepository.selectByUserId(userId, keyword, offset, pageSize);
        int total = favoriteRepository.countByUserId(userId);
        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 加入收藏；上限校验与幂等由仓储层 ON CONFLICT 保证。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addFavorite(String userId, String favoriteUserId, String favoriteUserName, String createBy) {
        if (favoriteRepository.exists(userId, favoriteUserId)) {
            return true;
        }
        if (favoriteRepository.countByUserId(userId) >= MAX_FAVORITES) {
            return false;
        }
        return favoriteRepository.add(userId, favoriteUserId, favoriteUserName, createBy);
    }

    /** 移除收藏 */
    @Transactional(rollbackFor = Exception.class)
    public boolean removeFavorite(String userId, String favoriteUserId) {
        return favoriteRepository.remove(userId, favoriteUserId);
    }

    /** 是否已收藏 */
    public boolean isFavorite(String userId, String favoriteUserId) {
        return favoriteRepository.exists(userId, favoriteUserId);
    }

    /** 收藏数量 */
    public int getFavoriteCount(String userId) {
        return favoriteRepository.countByUserId(userId);
    }

    /** 20261201-chenweihua：取全部有效收藏 ID（字符串形态，与缓存值归一化口径一致） */
    public List<String> getAllUserIds(String userId) {
        return favoriteRepository.selectAllIdsByUserId(userId);
    }

    /**
     * 20261201-chenweihua：整体替换收藏名单。
     * 清空与写入必须同事务，否则中途失败会留下空名单。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean replaceAll(String userId, List<String> favoriteUserIds, String createBy) {
        favoriteRepository.clearAll(userId);
        favoriteRepository.batchInsert(userId, favoriteUserIds, createBy);
        return true;
    }
}
