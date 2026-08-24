package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageFavoriteDTO;
import org.flowengine.application.im.service.ImFavoriteApplicationService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * 消息收藏应用服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
public class ImFavoriteApplicationServiceImpl implements ImFavoriteApplicationService {

    private static final ConcurrentHashMap<String, MessageFavoriteDTO> FAVORITE_INDEX = new ConcurrentHashMap<>();
    private static final AtomicLong ID_COUNTER = new AtomicLong(1);

    @Override
    public boolean addFavorite(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            log.warn("[Favorite] 添加收藏失败: 用户未登录");
            return false;
        }
        if (msgId == null || msgId.isEmpty()) {
            log.warn("[Favorite] 添加收藏失败: 消息ID为空");
            return false;
        }
        String key = userId + "_" + msgId;
        if (FAVORITE_INDEX.containsKey(key)) {
            log.info("[Favorite] 消息已收藏: msgId={}", msgId);
            return true;
        }
        MessageFavoriteDTO favorite = new MessageFavoriteDTO();
        favorite.setId(String.valueOf(ID_COUNTER.getAndIncrement()));
        favorite.setUserId(String.valueOf(userId));
        favorite.setMsgId(msgId);
        favorite.setCreateTime(LocalDateTime.now());
        FAVORITE_INDEX.put(key, favorite);
        log.info("[Favorite] 添加收藏成功: msgId={}, userId={}", msgId, userId);
        return true;
    }

    @Override
    public boolean removeFavorite(String id) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            log.warn("[Favorite] 取消收藏失败: 用户未登录");
            return false;
        }
        String prefix = userId + "_";
        List<String> keysToRemove = FAVORITE_INDEX.keySet().stream()
                .filter(k -> k.startsWith(prefix))
                .filter(k -> FAVORITE_INDEX.get(k).getId().equals(id))
                .collect(Collectors.toList());
        if (keysToRemove.isEmpty()) {
            log.warn("[Favorite] 取消收藏失败: 收藏记录不存在: id={}", id);
            return false;
        }
        keysToRemove.forEach(FAVORITE_INDEX::remove);
        log.info("[Favorite] 取消收藏成功: id={}, userId={}", id, userId);
        return true;
    }

    @Override
    public List<MessageFavoriteDTO> getFavoriteList(Integer page, Integer pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            log.warn("[Favorite] 获取收藏列表失败: 用户未登录");
            return new ArrayList<>();
        }
        String prefix = userId + "_";
        List<MessageFavoriteDTO> userFavorites = FAVORITE_INDEX.values().stream()
                .filter(f -> f.getUserId() != null && f.getUserId().equals(String.valueOf(userId)))
                .sorted((a, b) -> b.getCreateTime().compareTo(a.getCreateTime()))
                .collect(Collectors.toList());
        int start = (page - 1) * pageSize;
        int end = Math.min(start + pageSize, userFavorites.size());
        if (start >= userFavorites.size()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(userFavorites.subList(start, end));
    }

    @Override
    public boolean isFavorited(String msgId) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return false;
        }
        String key = userId + "_" + msgId;
        return FAVORITE_INDEX.containsKey(key);
    }

    private Long getCurrentUserId() {
        try {
            Object userIdObj = org.springframework.web.context.request.RequestContextHolder
                    .getRequestAttributes() != null
                    ? org.springframework.web.context.request.RequestContextHolder
                            .getRequestAttributes()
                            .getAttribute("userId", org.springframework.web.context.request.RequestAttributes.SCOPE_REQUEST)
                    : null;
            if (userIdObj instanceof Long) {
                return (Long) userIdObj;
            } else if (userIdObj instanceof Integer) {
                return ((Integer) userIdObj).longValue();
            } else if (userIdObj instanceof String) {
                return Long.parseLong((String) userIdObj);
            }
            Object saUserId = cn.dev33.satoken.stp.StpUtil.getLoginIdAsLong();
            if (saUserId != null) {
                if (saUserId instanceof Long) {
                    return (Long) saUserId;
                } else if (saUserId instanceof Integer) {
                    return ((Integer) saUserId).longValue();
                } else if (saUserId instanceof String) {
                    return Long.parseLong((String) saUserId);
                }
            }
        } catch (Exception e) {
            log.trace("[Favorite] 获取当前用户ID失败: {}", e.getMessage());
        }
        return null;
    }
}
