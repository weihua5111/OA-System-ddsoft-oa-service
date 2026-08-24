package org.flowengine.cms.infrastructure.cms.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.cms.infrastructure.cms.persistence.FeCmsArticlePO;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * CMS文章缓存服务（基础设施层）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CmsArticleCacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String ARTICLE_CACHE_PREFIX = "cms:article:";
    private static final String ARTICLE_LIST_PREFIX = "cms:article:list:";
    private static final long DEFAULT_CACHE_TTL = 30; // 30分钟

    /**
     * 获取文章缓存
     */
    public FeCmsArticlePO getArticle(Long id) {
        String key = ARTICLE_CACHE_PREFIX + id;
        Object value = redisTemplate.opsForValue().get(key);
        if (value instanceof FeCmsArticlePO) {
            log.debug("Cache hit for article: {}", id);
            return (FeCmsArticlePO) value;
        }
        return null;
    }

    /**
     * 设置文章缓存
     */
    public void setArticle(Long id, FeCmsArticlePO article) {
        String key = ARTICLE_CACHE_PREFIX + id;
        redisTemplate.opsForValue().set(key, article, DEFAULT_CACHE_TTL, TimeUnit.MINUTES);
        log.debug("Cache set for article: {}", id);
    }

    /**
     * 删除文章缓存
     */
    public void deleteArticle(Long id) {
        String key = ARTICLE_CACHE_PREFIX + id;
        redisTemplate.delete(key);
        log.debug("Cache deleted for article: {}", id);
    }

    /**
     * 获取文章列表缓存
     */
    @SuppressWarnings("unchecked")
    public List<FeCmsArticlePO> getArticleList(String cacheKey) {
        String key = ARTICLE_LIST_PREFIX + cacheKey;
        Object value = redisTemplate.opsForValue().get(key);
        if (value instanceof List) {
            log.debug("Cache hit for article list: {}", cacheKey);
            return (List<FeCmsArticlePO>) value;
        }
        return null;
    }

    /**
     * 设置文章列表缓存
     */
    public void setArticleList(String cacheKey, List<FeCmsArticlePO> articles) {
        String key = ARTICLE_LIST_PREFIX + cacheKey;
        redisTemplate.opsForValue().set(key, articles, 10, TimeUnit.MINUTES);
        log.debug("Cache set for article list: {}", cacheKey);
    }

    /**
     * 清除文章列表缓存
     */
    public void clearArticleListCache() {
        RedisUtils.deleteKeys(ARTICLE_LIST_PREFIX + "*");
        log.debug("Cleared all article list cache");
    }

    /**
     * 获取热门文章缓存
     */
    @SuppressWarnings("unchecked")
    public List<FeCmsArticlePO> getHotArticles(Long siteId, int limit) {
        String key = "cms:article:hot:" + siteId + ":" + limit;
        Object value = redisTemplate.opsForValue().get(key);
        if (value instanceof List) {
            return (List<FeCmsArticlePO>) value;
        }
        return null;
    }

    /**
     * 设置热门文章缓存
     */
    public void setHotArticles(Long siteId, int limit, List<FeCmsArticlePO> articles) {
        String key = "cms:article:hot:" + siteId + ":" + limit;
        redisTemplate.opsForValue().set(key, articles, 15, TimeUnit.MINUTES);
    }
}
