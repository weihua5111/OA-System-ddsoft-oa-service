package org.flowengine.wiki.infrastructure.wiki.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 词条缓存服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WikiCacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String KEY_PREFIX = "wiki:article:";
    private static final String KEY_LIST = "wiki:list:";
    private static final String KEY_HOT = "wiki:hot";
    private static final String KEY_LATEST = "wiki:latest";
    private static final String KEY_CATEGORY = "wiki:category:";
    private static final String KEY_FAVORITE = "wiki:favorite:";
    private static final String KEY_LIKE = "wiki:like:";

    private static final long DEFAULT_CACHE_TTL = 30;
    private static final long LIST_CACHE_TTL = 5;

    /**
     * 缓存词条详情
     */
    public void cacheArticle(Long id, Object article) {
        try {
            String key = KEY_PREFIX + id;
            redisTemplate.opsForValue().set(key, article, Duration.ofMinutes(DEFAULT_CACHE_TTL));
        } catch (Exception e) {
            log.error("缓存词条详情失败: id={}", id, e);
        }
    }

    /**
     * 获取缓存词条
     */
    @SuppressWarnings("unchecked")
    public <T> T getCachedArticle(Long id) {
        try {
            String key = KEY_PREFIX + id;
            return (T) redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.error("获取缓存词条失败: id={}", id, e);
            return null;
        }
    }

    /**
     * 删除词条缓存
     */
    public void evictArticle(Long id) {
        try {
            String key = KEY_PREFIX + id;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.error("删除词条缓存失败: id={}", id, e);
        }
    }

    /**
     * 缓存词条列表
     */
    public void cacheArticleList(String listKey, Object list) {
        try {
            String key = KEY_LIST + listKey;
            redisTemplate.opsForValue().set(key, list, Duration.ofMinutes(LIST_CACHE_TTL));
        } catch (Exception e) {
            log.error("缓存词条列表失败: key={}", listKey, e);
        }
    }

    /**
     * 获取缓存列表
     */
    @SuppressWarnings("unchecked")
    public <T> T getCachedList(String listKey) {
        try {
            String key = KEY_LIST + listKey;
            return (T) redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.error("获取缓存列表失败: key={}", listKey, e);
            return null;
        }
    }

    /**
     * 删除列表缓存
     */
    public void evictListCache(String pattern) {
        try {
            String key = KEY_LIST + pattern;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.error("删除列表缓存失败: pattern={}", pattern, e);
        }
    }

    /**
     * 缓存热门词条
     */
    public void cacheHotArticles(Object list) {
        try {
            redisTemplate.opsForValue().set(KEY_HOT, list, Duration.ofMinutes(LIST_CACHE_TTL));
        } catch (Exception e) {
            log.error("缓存热门词条失败", e);
        }
    }

    /**
     * 获取热门词条
     */
    @SuppressWarnings("unchecked")
    public <T> T getHotArticles() {
        try {
            return (T) redisTemplate.opsForValue().get(KEY_HOT);
        } catch (Exception e) {
            log.error("获取热门词条失败", e);
            return null;
        }
    }

    /**
     * 缓存最新词条
     */
    public void cacheLatestArticles(Object list) {
        try {
            redisTemplate.opsForValue().set(KEY_LATEST, list, Duration.ofMinutes(LIST_CACHE_TTL));
        } catch (Exception e) {
            log.error("缓存最新词条失败", e);
        }
    }

    /**
     * 获取最新词条
     */
    @SuppressWarnings("unchecked")
    public <T> T getLatestArticles() {
        try {
            return (T) redisTemplate.opsForValue().get(KEY_LATEST);
        } catch (Exception e) {
            log.error("获取最新词条失败", e);
            return null;
        }
    }

    /**
     * 缓存分类
     */
    public void cacheCategory(Long categoryId, Object category) {
        try {
            String key = KEY_CATEGORY + categoryId;
            redisTemplate.opsForValue().set(key, category, Duration.ofMinutes(DEFAULT_CACHE_TTL));
        } catch (Exception e) {
            log.error("缓存分类失败: id={}", categoryId, e);
        }
    }

    /**
     * 获取缓存分类
     */
    @SuppressWarnings("unchecked")
    public <T> T getCachedCategory(Long categoryId) {
        try {
            String key = KEY_CATEGORY + categoryId;
            return (T) redisTemplate.opsForValue().get(key);
        } catch (Exception e) {
            log.error("获取缓存分类失败: id={}", categoryId, e);
            return null;
        }
    }

    /**
     * 检查用户是否点赞
     */
    public boolean hasUserLiked(Long userId, Long articleId) {
        try {
            String key = KEY_LIKE + articleId + ":" + userId;
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.error("检查点赞状态失败: userId={}, articleId={}", userId, articleId, e);
            return false;
        }
    }

    /**
     * 设置点赞状态
     */
    public void setUserLiked(Long userId, Long articleId) {
        try {
            String key = KEY_LIKE + articleId + ":" + userId;
            redisTemplate.opsForValue().set(key, "1", Duration.ofDays(30));
        } catch (Exception e) {
            log.error("设置点赞状态失败: userId={}, articleId={}", userId, articleId, e);
        }
    }

    /**
     * 移除点赞状态
     */
    public void removeUserLiked(Long userId, Long articleId) {
        try {
            String key = KEY_LIKE + articleId + ":" + userId;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.error("移除点赞状态失败: userId={}, articleId={}", userId, articleId, e);
        }
    }

    /**
     * 检查用户是否收藏
     */
    public boolean hasUserFavorited(Long userId, Long articleId) {
        try {
            String key = KEY_FAVORITE + articleId + ":" + userId;
            return Boolean.TRUE.equals(redisTemplate.hasKey(key));
        } catch (Exception e) {
            log.error("检查收藏状态失败: userId={}, articleId={}", userId, articleId, e);
            return false;
        }
    }

    /**
     * 设置收藏状态
     */
    public void setUserFavorited(Long userId, Long articleId) {
        try {
            String key = KEY_FAVORITE + articleId + ":" + userId;
            redisTemplate.opsForValue().set(key, "1", Duration.ofDays(30));
        } catch (Exception e) {
            log.error("设置收藏状态失败: userId={}, articleId={}", userId, articleId, e);
        }
    }

    /**
     * 移除收藏状态
     */
    public void removeUserFavorited(Long userId, Long articleId) {
        try {
            String key = KEY_FAVORITE + articleId + ":" + userId;
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.error("移除收藏状态失败: userId={}, articleId={}", userId, articleId, e);
        }
    }

    /**
     * 清除所有缓存
     */
    public void clearAllCache() {
        try {
            redisTemplate.delete(redisTemplate.keys("wiki:*"));
        } catch (Exception e) {
            log.error("清除所有缓存失败", e);
        }
    }
}
