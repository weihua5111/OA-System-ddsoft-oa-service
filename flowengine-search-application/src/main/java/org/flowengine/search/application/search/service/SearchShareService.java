package org.flowengine.search.application.search.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.search.infrastructure.search.mapper.FeSearchShareMapper;
import org.flowengine.search.infrastructure.search.persistence.FeSearchSharePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 搜索分享服务
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchShareService {

    private static final int MAX_SHARE_SIZE = 50;

    private final FeSearchShareMapper shareMapper;
    private final SearchCacheService cacheService;

    /**
     * 分享搜索结果给多个用户
     */
    @Transactional(rollbackFor = Exception.class)
    public void shareToUsers(String shareUserId, String shareUserName,
                             List<String> receiveUserIds, String title,
                             String content, String sourceModule,
                             String sourceId, String accessUrl) {
        for (String receiveUserId : receiveUserIds) {
            FeSearchSharePO share = new FeSearchSharePO();
            share.setShareUserId(shareUserId);
            share.setShareUserName(shareUserName);
            share.setReceiveUserId(receiveUserId);
            share.setTitle(title);
            share.setContent(content);
            share.setSourceModule(sourceModule);
            share.setSourceId(sourceId);
            share.setAccessUrl(accessUrl);
            share.setReadStatus("0");
            share.setCreateTime(LocalDateTime.now());
            share.setDelFlag("0");
            shareMapper.insert(share);
            cacheService.evictShareToMeCache(receiveUserId);
        }
        cacheService.evictMyShareCache(shareUserId);
    }

    /**
     * 获取分享给我的列表
     */
    public Map<String, Object> getSharedToMe(String userId, int limit) {
        if (limit <= 0) {
            limit = MAX_SHARE_SIZE;
        }

        String cacheKey = "search:share:tome:" + userId;
        @SuppressWarnings("unchecked")
        Map<String, Object> cached = cacheService.getFromCache(cacheKey, Map.class);
        if (cached != null) {
            return cached;
        }

        List<FeSearchSharePO> shares = shareMapper.selectSharedToMe(userId, limit);
        int unreadCount = shareMapper.countUnread(userId);

        Map<String, Object> result = new HashMap<>();
        result.put("shares", shares);
        result.put("unreadCount", unreadCount);

        cacheService.putToCache(cacheKey, result, 2);
        return result;
    }

    /**
     * 获取我分享的列表
     */
    public List<FeSearchSharePO> getMyShares(String userId, int limit) {
        if (limit <= 0) {
            limit = MAX_SHARE_SIZE;
        }

        String cacheKey = "search:share:mine:" + userId;
        @SuppressWarnings("unchecked")
        List<FeSearchSharePO> cached = cacheService.getFromCache(cacheKey, List.class);
        if (cached != null) {
            return cached;
        }

        List<FeSearchSharePO> shares = shareMapper.selectMyShares(userId, limit);
        cacheService.putToCache(cacheKey, shares, 2);
        return shares;
    }

    /**
     * 标记分享为已读
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markAsRead(String userId, String shareId) {
        int affected = shareMapper.markAsRead(shareId, userId);
        if (affected > 0) {
            cacheService.evictShareToMeCache(userId);
            return true;
        }
        return false;
    }

    /**
     * 全部标记为已读
     */
    @Transactional(rollbackFor = Exception.class)
    public int markAllAsRead(String userId) {
        int affected = shareMapper.markAllAsRead(userId);
        if (affected > 0) {
            cacheService.evictShareToMeCache(userId);
        }
        return affected;
    }

    /**
     * 删除分享记录
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteShare(String userId, String shareId) {
        FeSearchSharePO share = shareMapper.selectById(shareId);
        if (share != null && userId.equals(share.getShareUserId())) {
            shareMapper.deleteById(shareId);
            cacheService.evictMyShareCache(userId);
            cacheService.evictShareToMeCache(share.getReceiveUserId());
            return true;
        }
        return false;
    }
}
