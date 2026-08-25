package org.flowengine.market.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.common.MarketConstants;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Market模块通用缓存服务 - 多级缓存版本
 * <p>
 * 对齐《高性能与高并发规范》第四章4.1-4.3节要求：
 * - 每个模块独立Redis缓存命名空间
 * - L1 Caffeine本地缓存 + L2 Redis分布式缓存
 * - 缓存更新遵循Cache-Aside模式
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketCacheService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== Caffeine L1 缓存注入 ====================
    @Qualifier("tenderListCache")
    private final Cache<String, Object> tenderListCache;
    @Qualifier("tenderDetailCache")
    private final Cache<String, Object> tenderDetailCache;
    @Qualifier("courseListCache")
    private final Cache<String, Object> courseListCache;
    @Qualifier("courseDetailCache")
    private final Cache<String, Object> courseDetailCache;
    @Qualifier("bookListCache")
    private final Cache<String, Object> bookListCache;
    @Qualifier("bookDetailCache")
    private final Cache<String, Object> bookDetailCache;
    @Qualifier("questionListCache")
    private final Cache<String, Object> questionListCache;
    @Qualifier("questionDetailCache")
    private final Cache<String, Object> questionDetailCache;
    @Qualifier("wikiListCache")
    private final Cache<String, Object> wikiListCache;
    @Qualifier("wikiDetailCache")
    private final Cache<String, Object> wikiDetailCache;
    @Qualifier("appListCache")
    private final Cache<String, Object> appListCache;
    @Qualifier("appDetailCache")
    private final Cache<String, Object> appDetailCache;
    @Qualifier("marketUserInfoCache")
    private final Cache<String, Object> marketUserInfoCache;
    @Qualifier("noticeListCache")
    private final Cache<String, Object> noticeListCache;
    @Qualifier("noticeDetailCache")
    private final Cache<String, Object> noticeDetailCache;
    @Qualifier("categoryListCache")
    private final Cache<String, Object> categoryListCache;
    @Qualifier("rankingListCache")
    private final Cache<String, Object> rankingListCache;
    @Qualifier("forumPostListCache")
    private final Cache<String, Object> forumPostListCache;
    @Qualifier("forumPostDetailCache")
    private final Cache<String, Object> forumPostDetailCache;

    // ==================== 招标缓存（L1 Caffeine + L2 Redis） ====================

    /**
     * 招标详情 - L1 查询
     */
    @SuppressWarnings("unchecked")
    public <T> T getTenderDetailFromL1(String id) {
        try {
            Object cached = tenderDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Market] L1命中 tender detail, id={}", id);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 tender detail, id={}", id, e);
        }
        return null;
    }

    /**
     * 招标详情 - L1 设置
     */
    public <T> void setTenderDetailToL1(String id, T data) {
        try {
            tenderDetailCache.put(id, data);
            log.debug("[Market] L1设置 tender detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 tender detail, id={}", id, e);
        }
    }

    /**
     * 招标详情 - L2 查询
     */
    @SuppressWarnings("unchecked")
    public <T> T getTenderDetailFromL2(String id) {
        try {
            String key = MarketConstants.CACHE_KEY_TENDER + id;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 tender detail, id={}", id);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 tender detail, id={}", id, e);
        }
        return null;
    }

    /**
     * 招标详情 - L2 设置
     */
    public <T> void setTenderDetailToL2(String id, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_TENDER + id;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 tender detail, id={}, ttl=30min", id);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 tender detail, id={}", id, e);
        }
    }

    /**
     * 招标详情缓存淘汰（L1 + L2）
     */
    public void evictTenderDetail(String id) {
        try {
            tenderDetailCache.invalidate(id);
            String key = MarketConstants.CACHE_KEY_TENDER + id;
            redisTemplate.delete(key);
            log.debug("[Market] 淘汰 tender detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 tender detail, id={}", id, e);
        }
    }

    /**
     * 招标列表缓存淘汰
     */
    public void evictTenderListCache() {
        try {
            tenderListCache.invalidateAll();
            String pattern = MarketConstants.CACHE_KEY_TENDER + "list:*";
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            log.debug("[Market] 淘汰 tender list cache");
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 tender list cache", e);
        }
    }

    // ==================== 图书缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getBookDetailFromL1(String id) {
        try {
            Object cached = bookDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Market] L1命中 book detail, id={}", id);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 book detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setBookDetailToL1(String id, T data) {
        try {
            bookDetailCache.put(id, data);
            log.debug("[Market] L1设置 book detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 book detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getBookDetailFromL2(String id) {
        try {
            String key = MarketConstants.CACHE_KEY_BOOK + id;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 book detail, id={}", id);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 book detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setBookDetailToL2(String id, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_BOOK + id;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 book detail, id={}, ttl=30min", id);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 book detail, id={}", id, e);
        }
    }

    public void evictBookDetail(String id) {
        try {
            bookDetailCache.invalidate(id);
            String key = MarketConstants.CACHE_KEY_BOOK + id;
            redisTemplate.delete(key);
            log.debug("[Market] 淘汰 book detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 book detail, id={}", id, e);
        }
    }

    public void evictBookListCache() {
        try {
            bookListCache.invalidateAll();
            String pattern = MarketConstants.CACHE_KEY_BOOK + "list:*";
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            log.debug("[Market] 淘汰 book list cache");
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 book list cache", e);
        }
    }

    // ==================== 问答缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getQuestionDetailFromL1(String id) {
        try {
            Object cached = questionDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Market] L1命中 question detail, id={}", id);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 question detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setQuestionDetailToL1(String id, T data) {
        try {
            questionDetailCache.put(id, data);
            log.debug("[Market] L1设置 question detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 question detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getQuestionDetailFromL2(String id) {
        try {
            String key = MarketConstants.CACHE_KEY_QUESTION + id;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 question detail, id={}", id);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 question detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setQuestionDetailToL2(String id, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_QUESTION + id;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 question detail, id={}, ttl=30min", id);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 question detail, id={}", id, e);
        }
    }

    public void evictQuestionDetail(String id) {
        try {
            questionDetailCache.invalidate(id);
            String key = MarketConstants.CACHE_KEY_QUESTION + id;
            redisTemplate.delete(key);
            log.debug("[Market] 淘汰 question detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 question detail, id={}", id, e);
        }
    }

    public void evictQuestionListCache() {
        try {
            questionListCache.invalidateAll();
            String pattern = MarketConstants.CACHE_KEY_QUESTION + "list:*";
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            log.debug("[Market] 淘汰 question list cache");
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 question list cache", e);
        }
    }

    // ==================== 百科缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getWikiDetailFromL1(String id) {
        try {
            Object cached = wikiDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Market] L1命中 wiki detail, id={}", id);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 wiki detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setWikiDetailToL1(String id, T data) {
        try {
            wikiDetailCache.put(id, data);
            log.debug("[Market] L1设置 wiki detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 wiki detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getWikiDetailFromL2(String id) {
        try {
            String key = MarketConstants.CACHE_KEY_ENTRY + id;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 wiki detail, id={}", id);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 wiki detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setWikiDetailToL2(String id, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_ENTRY + id;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 wiki detail, id={}, ttl=30min", id);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 wiki detail, id={}", id, e);
        }
    }

    public void evictWikiDetail(String id) {
        try {
            wikiDetailCache.invalidate(id);
            String key = MarketConstants.CACHE_KEY_ENTRY + id;
            redisTemplate.delete(key);
            log.debug("[Market] 淘汰 wiki detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 wiki detail, id={}", id, e);
        }
    }

    public void evictWikiListCache() {
        try {
            wikiListCache.invalidateAll();
            String pattern = MarketConstants.CACHE_KEY_ENTRY + "list:*";
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            log.debug("[Market] 淘汰 wiki list cache");
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 wiki list cache", e);
        }
    }

    // ==================== 应用缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getAppDetailFromL1(String id) {
        try {
            Object cached = appDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Market] L1命中 app detail, id={}", id);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 app detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setAppDetailToL1(String id, T data) {
        try {
            appDetailCache.put(id, data);
            log.debug("[Market] L1设置 app detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 app detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getAppDetailFromL2(String id) {
        try {
            String key = MarketConstants.CACHE_KEY_APP + id;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 app detail, id={}", id);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 app detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setAppDetailToL2(String id, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_APP + id;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 app detail, id={}, ttl=30min", id);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 app detail, id={}", id, e);
        }
    }

    public void evictAppDetail(String id) {
        try {
            appDetailCache.invalidate(id);
            String key = MarketConstants.CACHE_KEY_APP + id;
            redisTemplate.delete(key);
            log.debug("[Market] 淘汰 app detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 app detail, id={}", id, e);
        }
    }

    // ==================== 通用缓存操作 ====================

    public void evictByPrefix(String prefix) {
        try {
            Set<String> keys = redisTemplate.keys(prefix);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            log.debug("[Market] 淘汰缓存, prefix={}", prefix);
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败, prefix={}", prefix, e);
        }
    }

    // ==================== 公告缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getNoticeDetailFromL1(String id) {
        try {
            Object cached = noticeDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Market] L1命中 notice detail, id={}", id);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 notice detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setNoticeDetailToL1(String id, T data) {
        try {
            noticeDetailCache.put(id, data);
            log.debug("[Market] L1设置 notice detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 notice detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getNoticeDetailFromL2(String id) {
        try {
            String key = MarketConstants.CACHE_KEY_NOTICE + id;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 notice detail, id={}", id);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 notice detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setNoticeDetailToL2(String id, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_NOTICE + id;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 notice detail, id={}, ttl=30min", id);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 notice detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getNoticePageFromL1(String cacheKey) {
        try {
            Object cached = noticeListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Market] L1命中 notice page, key={}", cacheKey);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 notice page, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setNoticePageToL1(String cacheKey, T data) {
        try {
            noticeListCache.put(cacheKey, data);
            log.debug("[Market] L1设置 notice page, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 notice page, key={}", cacheKey, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getNoticePageFromL2(String cacheKey) {
        try {
            String key = MarketConstants.CACHE_KEY_NOTICE + "page:" + cacheKey;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 notice page, key={}", cacheKey);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 notice page, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setNoticePageToL2(String cacheKey, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_NOTICE + "page:" + cacheKey;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 notice page, key={}, ttl=30min", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 notice page, key={}", cacheKey, e);
        }
    }

    // ==================== 分类缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getCategoryListFromL1(String cacheKey) {
        try {
            Object cached = categoryListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Market] L1命中 category list, key={}", cacheKey);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 category list, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setCategoryListToL1(String cacheKey, T data) {
        try {
            categoryListCache.put(cacheKey, data);
            log.debug("[Market] L1设置 category list, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 category list, key={}", cacheKey, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getCategoryListFromL2(String cacheKey) {
        try {
            String key = MarketConstants.CACHE_KEY_CATEGORY + "list:" + cacheKey;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 category list, key={}", cacheKey);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 category list, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setCategoryListToL2(String cacheKey, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_CATEGORY + "list:" + cacheKey;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 category list, key={}, ttl=30min", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 category list, key={}", cacheKey, e);
        }
    }

    // ==================== 排行榜缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getBookRankingFromL1(String cacheKey) {
        try {
            Object cached = rankingListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Market] L1命中 book ranking, key={}", cacheKey);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 book ranking, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setBookRankingToL1(String cacheKey, T data) {
        try {
            rankingListCache.put(cacheKey, data);
            log.debug("[Market] L1设置 book ranking, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 book ranking, key={}", cacheKey, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getBookRankingFromL2(String cacheKey) {
        try {
            String key = MarketConstants.CACHE_KEY_RANKING + "book:" + cacheKey;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 book ranking, key={}", cacheKey);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 book ranking, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setBookRankingToL2(String cacheKey, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_RANKING + "book:" + cacheKey;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 book ranking, key={}, ttl=30min", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 book ranking, key={}", cacheKey, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getContributorRankingFromL1(String cacheKey) {
        try {
            Object cached = rankingListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Market] L1命中 contributor ranking, key={}", cacheKey);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 contributor ranking, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setContributorRankingToL1(String cacheKey, T data) {
        try {
            rankingListCache.put(cacheKey, data);
            log.debug("[Market] L1设置 contributor ranking, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 contributor ranking, key={}", cacheKey, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getContributorRankingFromL2(String cacheKey) {
        try {
            String key = MarketConstants.CACHE_KEY_RANKING + "contributor:" + cacheKey;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 contributor ranking, key={}", cacheKey);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 contributor ranking, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setContributorRankingToL2(String cacheKey, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_RANKING + "contributor:" + cacheKey;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 contributor ranking, key={}, ttl=30min", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 contributor ranking, key={}", cacheKey, e);
        }
    }

    // ==================== 论坛帖子缓存 ====================

    @SuppressWarnings("unchecked")
    public <T> T getForumPostDetailFromL1(String id) {
        try {
            Object cached = forumPostDetailCache.getIfPresent(id);
            if (cached != null) {
                log.debug("[Market] L1命中 forum post detail, id={}", id);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 forum post detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setForumPostDetailToL1(String id, T data) {
        try {
            forumPostDetailCache.put(id, data);
            log.debug("[Market] L1设置 forum post detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 forum post detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getForumPostDetailFromL2(String id) {
        try {
            String key = MarketConstants.CACHE_KEY_FORUM + id;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 forum post detail, id={}", id);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 forum post detail, id={}", id, e);
        }
        return null;
    }

    public <T> void setForumPostDetailToL2(String id, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_FORUM + id;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 forum post detail, id={}, ttl=30min", id);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 forum post detail, id={}", id, e);
        }
    }

    public void evictForumPostDetail(String id) {
        try {
            forumPostDetailCache.invalidate(id);
            String key = MarketConstants.CACHE_KEY_FORUM + id;
            redisTemplate.delete(key);
            log.debug("[Market] 淘汰 forum post detail, id={}", id);
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 forum post detail, id={}", id, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getForumPostPageFromL1(String cacheKey) {
        try {
            Object cached = forumPostListCache.getIfPresent(cacheKey);
            if (cached != null) {
                log.debug("[Market] L1命中 forum post page, key={}", cacheKey);
                return (T) cached;
            }
        } catch (Exception e) {
            log.warn("[Market] L1获取失败 forum post page, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setForumPostPageToL1(String cacheKey, T data) {
        try {
            forumPostListCache.put(cacheKey, data);
            log.debug("[Market] L1设置 forum post page, key={}", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L1设置失败 forum post page, key={}", cacheKey, e);
        }
    }

    @SuppressWarnings("unchecked")
    public <T> T getForumPostPageFromL2(String cacheKey) {
        try {
            String key = MarketConstants.CACHE_KEY_FORUM + "page:" + cacheKey;
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                log.debug("[Market] L2命中 forum post page, key={}", cacheKey);
                return (T) objectMapper.convertValue(cached, new TypeReference<Object>() {});
            }
        } catch (Exception e) {
            log.warn("[Market] L2获取失败 forum post page, key={}", cacheKey, e);
        }
        return null;
    }

    public <T> void setForumPostPageToL2(String cacheKey, T data) {
        try {
            String key = MarketConstants.CACHE_KEY_FORUM + "page:" + cacheKey;
            redisTemplate.opsForValue().set(key, data, Duration.ofMinutes(30));
            log.debug("[Market] L2设置 forum post page, key={}, ttl=30min", cacheKey);
        } catch (Exception e) {
            log.warn("[Market] L2设置失败 forum post page, key={}", cacheKey, e);
        }
    }

    public void evictForumPostListCache() {
        try {
            forumPostListCache.invalidateAll();
            String pattern = MarketConstants.CACHE_KEY_FORUM + "page:*";
            Set<String> keys = redisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                redisTemplate.delete(keys);
            }
            log.debug("[Market] 淘汰 forum post list cache");
        } catch (Exception e) {
            log.warn("[Market] 淘汰失败 forum post list cache", e);
        }
    }
}
