package org.flowengine.community.domain.service.oa;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.common.oa.OaConstants;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * OA模块缓存服务实现（Infrastructure Domain Service）
 * <p>
 * 20260706-陈伟华-阶段 3.3 完整实现：原 stub 实现只委托给被删除的 {@code config.OaCacheService}，
 * 本类把真实缓存逻辑全部合并进这里，删除原 config 包下的重复 @Component 实现，
 * 解决双重 bean 冲突。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@Primary
@RequiredArgsConstructor
public class OaCacheServiceImpl implements OaCacheService {

    private final RedisTemplate<String, Object> redisTemplate;
    private final RedissonClient redissonClient;

    @Qualifier("taskListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> taskListCache;
    @Qualifier("taskDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> taskDetailCache;
    @Qualifier("taskStatCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> taskStatCache;
    @Qualifier("projectListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> projectListCache;
    @Qualifier("projectDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> projectDetailCache;
    @Qualifier("meetingListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> meetingListCache;
    @Qualifier("meetingDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> meetingDetailCache;
    @Qualifier("meetingRoomCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> meetingRoomCache;
    @Qualifier("worklistCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> worklistCache;
    @Qualifier("contractListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> contractListCache;
    @Qualifier("contractDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> contractDetailCache;
    @Qualifier("topicListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> topicListCache;
    @Qualifier("topicDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> topicDetailCache;
    @Qualifier("oaDictCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> oaDictCache;
    @Qualifier("serviceListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> serviceListCache;
    @Qualifier("serviceDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> serviceDetailCache;
    @Qualifier("serviceCategoryCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> serviceCategoryCache;
    @Qualifier("platformListCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> platformListCache;
    @Qualifier("platformDetailCache")
    private final com.github.benmanes.caffeine.cache.Cache<String, Object> platformDetailCache;

    private static final long L1_TTL_TASK_LIST = 30;
    private static final long L1_TTL_TASK_DETAIL = 60;
    private static final long L1_TTL_TASK_STAT = 30;
    private static final long L1_TTL_PROJECT_LIST = 60;
    private static final long L1_TTL_PROJECT_DETAIL = 120;
    private static final long L1_TTL_MEETING_LIST = 30;
    private static final long L1_TTL_MEETING_DETAIL = 60;
    private static final long L1_TTL_MEETING_ROOM = 300;
    private static final long L1_TTL_WORKLIST = 30;
    private static final long L1_TTL_CONTRACT_LIST = 120;
    private static final long L1_TTL_CONTRACT_DETAIL = 300;
    private static final long L1_TTL_TOPIC_LIST = 60;
    private static final long L1_TTL_TOPIC_DETAIL = 120;
    private static final long L1_TTL_DICT = 1800;
    private static final long L1_TTL_SERVICE_LIST = 60;
    private static final long L1_TTL_SERVICE_DETAIL = 120;
    private static final long L1_TTL_SERVICE_CATEGORY = 300;
    private static final long L1_TTL_PLATFORM_LIST = 60;
    private static final long L1_TTL_PLATFORM_DETAIL = 120;

    private static final long L2_TTL_LIST = 5;
    private static final long L2_TTL_DETAIL = 10;
    private static final long L2_TTL_STAT = 2;

    @SuppressWarnings("unchecked")
    public <T> T getFromL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key) {
        Object value = cache.getIfPresent(key);
        if (value != null) {
            log.debug("OaCache L1 hit: {}", key);
            return (T) value;
        }
        return null;
    }

    public void setToL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key, Object value, long ttlSeconds) {
        cache.put(key, value);
        log.debug("OaCache L1 set: {}, ttl: {}s", key, ttlSeconds);
    }

    public void evictL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key) {
        cache.invalidate(key);
        log.debug("OaCache L1 evict: {}", key);
    }

    @SuppressWarnings("unchecked")
    public <T> T getFromL2(String key) {
        Object value = redisTemplate.opsForValue().get(key);
        if (value != null) {
            log.debug("OaCache L2 hit: {}", key);
        }
        return (T) value;
    }

    public void setToL2(String key, Object value, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, timeout, unit);
        log.debug("OaCache L2 set: {}, ttl: {} {}", key, timeout, unit);
    }

    public void evictL2(String key) {
        redisTemplate.delete(key);
        log.debug("OaCache L2 evict: {}", key);
    }

    public void evictL2ByPattern(String pattern) {
        var keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.debug("OaCache L2 evict by pattern: {}", pattern);
        }
    }

    public void evictL1ByPattern(String pattern) {
        log.debug("OaCache L1 evict by pattern: {}", pattern);
    }

    public void evictProjectCache(String projectId) {
        evictProjectListCache();
        evictProjectDetailCache(projectId);
    }

    public void evictPattern(String pattern) {
        projectListCache.invalidateAll();
        projectDetailCache.invalidateAll();
        evictL2ByPattern(pattern);
        log.debug("OaCache evict by pattern: {}", pattern);
    }

    // ============== 缓存Key构建 ==============

    public String taskListKey(String suffix) {
        return OaConstants.CACHE_TASK_LIST + suffix;
    }

    public String taskDetailKey(String id) {
        return OaConstants.CACHE_TASK_DETAIL + id;
    }

    public String taskStatKey(String suffix) {
        return OaConstants.CACHE_TASK_STAT + suffix;
    }

    public String projectListKey(String suffix) {
        return OaConstants.CACHE_PROJECT_LIST + suffix;
    }

    public String projectDetailKey(String id) {
        return OaConstants.CACHE_PROJECT_DETAIL + id;
    }

    public String meetingListKey(String suffix) {
        return OaConstants.CACHE_MEETING_LIST + suffix;
    }

    public String meetingDetailKey(String id) {
        return OaConstants.CACHE_MEETING_DETAIL + id;
    }

    public String meetingRoomKey(String id) {
        return OaConstants.CACHE_MEETING_ROOM + id;
    }

    public String worklistKey(String suffix) {
        return OaConstants.CACHE_WORKLIST + suffix;
    }

    public String workorderListKey(String suffix) {
        return OaConstants.CACHE_WORKORDER_LIST + suffix;
    }

    public String workorderDetailKey(String id) {
        return OaConstants.CACHE_WORKORDER_DETAIL + id;
    }

    public String contractListKey(String suffix) {
        return OaConstants.CACHE_CONTRACT_LIST + suffix;
    }

    public String contractDetailKey(String id) {
        return OaConstants.CACHE_CONTRACT_DETAIL + id;
    }

    public String topicListKey(String suffix) {
        return OaConstants.CACHE_TOPIC_LIST + suffix;
    }

    public String topicDetailKey(String id) {
        return OaConstants.CACHE_TOPIC_DETAIL + id;
    }

    public String dictKey(String type) {
        return OaConstants.CACHE_DICT + type;
    }

    // ============== 分布式锁 ==============

    public RLock getLock(String lockKey) {
        return redissonClient.getLock(lockKey);
    }

    public boolean tryLock(String lockKey, long waitTime, long leaseTime, TimeUnit unit) {
        try {
            return redissonClient.getLock(lockKey).tryLock(waitTime, leaseTime, unit);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void unlock(String lockKey) {
        redissonClient.getLock(lockKey).unlock();
    }

    // ============== 任务缓存快捷方法 ==============

    public Object getTaskListFromL1(String key) {
        return getFromL1(taskListCache, key);
    }

    public void setTaskListToL1(String key, Object value) {
        setToL1(taskListCache, key, value, L1_TTL_TASK_LIST);
    }

    public Object getFromL2TaskList(String key) {
        return getFromL2(taskListKey(key));
    }

    public void setToL2TaskList(String key, Object value) {
        setToL2(taskListKey(key), value, L2_TTL_LIST, TimeUnit.MINUTES);
    }

    public void evictTaskListCache() {
        taskListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_TASK_LIST + "*");
    }

    public Object getTaskDetailFromL1(String key) {
        return getFromL1(taskDetailCache, key);
    }

    public void setTaskDetailToL1(String key, Object value) {
        setToL1(taskDetailCache, key, value, L1_TTL_TASK_DETAIL);
    }

    public Object getFromL2TaskDetail(String key) {
        return getFromL2(taskDetailKey(key));
    }

    public void setToL2TaskDetail(String key, Object value) {
        setToL2(taskDetailKey(key), value, L2_TTL_DETAIL, TimeUnit.MINUTES);
    }

    public void evictTaskDetailCache(String id) {
        evictL1(taskDetailCache, taskDetailKey(id));
        evictL2(taskDetailKey(id));
    }

    public Object getFromL1TaskList(String key) {
        return getFromL1(taskListCache, key);
    }

    public void setToL1TaskList(String key, Object value, int ttlSeconds) {
        setToL1(taskListCache, key, value, ttlSeconds);
    }

    public Object getFromL1TaskStat(String key) {
        return getFromL1(taskStatCache, key);
    }

    public void setToL1TaskStat(String key, Object value, int ttlSeconds) {
        setToL1(taskStatCache, key, value, ttlSeconds);
    }

    // ============== 项目缓存快捷方法 ==============

    public Object getProjectListFromL1(String key) {
        return getFromL1(projectListCache, key);
    }

    public void setProjectListToL1(String key, Object value) {
        setToL1(projectListCache, key, value, L1_TTL_PROJECT_LIST);
    }

    public void evictProjectListCache() {
        projectListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_PROJECT_LIST + "*");
    }

    public Object getProjectDetailFromL1(String key) {
        return getFromL1(projectDetailCache, key);
    }

    public void setProjectDetailToL1(String key, Object value) {
        setToL1(projectDetailCache, key, value, L1_TTL_PROJECT_DETAIL);
    }

    public void evictProjectDetailCache(String id) {
        evictL1(projectDetailCache, projectDetailKey(id));
        evictL2(projectDetailKey(id));
    }

    // ============== 会议缓存快捷方法 ==============

    public Object getMeetingListFromL1(String key) {
        return getFromL1(meetingListCache, key);
    }

    public void setMeetingListToL1(String key, Object value) {
        setToL1(meetingListCache, key, value, L1_TTL_MEETING_LIST);
    }

    public void evictMeetingListCache() {
        meetingListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_MEETING_LIST + "*");
    }

    public Object getMeetingDetailFromL1(String key) {
        return getFromL1(meetingDetailCache, key);
    }

    public void setMeetingDetailToL1(String key, Object value) {
        setToL1(meetingDetailCache, key, value, L1_TTL_MEETING_DETAIL);
    }

    public void evictMeetingDetailCache(String id) {
        evictL1(meetingDetailCache, meetingDetailKey(id));
        evictL2(meetingDetailKey(id));
    }

    // ============== 工作清单缓存快捷方法 ==============

    public Object getWorklistFromL1(String key) {
        return getFromL1(worklistCache, key);
    }

    public void setWorklistToL1(String key, Object value) {
        setToL1(worklistCache, key, value, L1_TTL_WORKLIST);
    }

    public void evictWorklistCache() {
        worklistCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_WORKLIST + "*");
    }

    // ============== 合同缓存快捷方法 ==============

    public Object getContractListFromL1(String key) {
        return getFromL1(contractListCache, key);
    }

    public void setContractListToL1(String key, Object value) {
        setToL1(contractListCache, key, value, L1_TTL_CONTRACT_LIST);
    }

    public void evictContractListCache() {
        contractListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_CONTRACT_LIST + "*");
    }

    public Object getContractDetailFromL1(String key) {
        return getFromL1(contractDetailCache, key);
    }

    public void setContractDetailToL1(String key, Object value) {
        setToL1(contractDetailCache, key, value, L1_TTL_CONTRACT_DETAIL);
    }

    public void evictContractDetailCache(String id) {
        evictL1(contractDetailCache, contractDetailKey(id));
        evictL2(contractDetailKey(id));
    }

    public void evictContractDetail(String id) {
        evictContractDetailCache(id);
    }

    public void evictContractListAll() {
        evictContractListCache();
    }

    // ============== 专题缓存快捷方法 ==============

    public Object getTopicListFromL1(String key) {
        return getFromL1(topicListCache, key);
    }

    public void setTopicListToL1(String key, Object value) {
        setToL1(topicListCache, key, value, L1_TTL_TOPIC_LIST);
    }

    public void evictTopicListCache() {
        topicListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_TOPIC_LIST + "*");
    }

    public Object getTopicDetailFromL1(String key) {
        return getFromL1(topicDetailCache, key);
    }

    public void setTopicDetailToL1(String key, Object value) {
        setToL1(topicDetailCache, key, value, L1_TTL_TOPIC_DETAIL);
    }

    public void evictTopicDetailCache(String id) {
        evictL1(topicDetailCache, topicDetailKey(id));
        evictL2(topicDetailKey(id));
    }

    // ============== 服务专题缓存快捷方法 ==============

    public Object getServiceSpecialFromL1(String key) {
        return getFromL1(serviceListCache, key);
    }

    public void setServiceSpecialToL1(String key, Object value) {
        setToL1(serviceListCache, key, value, L1_TTL_SERVICE_LIST);
    }

    public void evictServiceSpecialCache() {
        serviceListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_SERVICE_LIST + "*");
    }

    public void evictServiceSpecialCache(Long id) {
        if (id != null) {
            evictL1(serviceListCache, OaConstants.CACHE_SERVICE_LIST + id);
            evictL2(OaConstants.CACHE_SERVICE_LIST + id);
        }
        evictServiceSpecialCache();
    }

    public void evictServiceSpecialCache(String keyword) {
        if (keyword != null) {
            evictL1(serviceListCache, OaConstants.CACHE_SERVICE_LIST + keyword);
            evictL2(OaConstants.CACHE_SERVICE_LIST + keyword);
        }
        evictServiceSpecialCache();
    }

    // ============== 服务(OA)缓存快捷方法 ==============

    public Object getServiceFromL1(String key) {
        return getFromL1(serviceListCache, key);
    }

    public void setServiceToL1(String key, Object value) {
        setToL1(serviceListCache, key, value, L1_TTL_SERVICE_LIST);
    }

    public Object getFromL2Service(String key) {
        return getFromL2(OaConstants.CACHE_SERVICE_LIST + key);
    }

    public Object getFromL2ServiceDetail(String key) {
        return getFromL2(OaConstants.CACHE_SERVICE_DETAIL + key);
    }

    public void setToL2Service(String key, Object value) {
        setToL2(OaConstants.CACHE_SERVICE_LIST + key, value, L2_TTL_LIST, TimeUnit.MINUTES);
    }

    public void setToL2ServiceDetail(String key, Object value) {
        setToL2(OaConstants.CACHE_SERVICE_DETAIL + key, value, L2_TTL_DETAIL, TimeUnit.MINUTES);
    }

    public void evictServiceCache() {
        serviceListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_SERVICE_LIST + "*");
    }

    public void evictServiceCache(Long id) {
        if (id != null) {
            evictL1(serviceListCache, OaConstants.CACHE_SERVICE_LIST + id);
            evictL2(OaConstants.CACHE_SERVICE_LIST + id);
            evictL1(serviceDetailCache, OaConstants.CACHE_SERVICE_DETAIL + id);
            evictL2(OaConstants.CACHE_SERVICE_DETAIL + id);
        }
        evictServiceCache();
    }

    public void evictServiceCache(String keyword) {
        if (keyword != null) {
            evictL1(serviceListCache, OaConstants.CACHE_SERVICE_LIST + keyword);
            evictL2(OaConstants.CACHE_SERVICE_LIST + keyword);
        }
        evictServiceCache();
    }

    // ============== 服务分类缓存快捷方法 ==============

    public Object getServiceCategoryFromL1(String key) {
        return getFromL1(serviceCategoryCache, key);
    }

    public void setServiceCategoryToL1(String key, Object value) {
        setToL1(serviceCategoryCache, key, value, L1_TTL_SERVICE_CATEGORY);
    }

    public Object getFromL2ServiceCategory(String key) {
        return getFromL2(OaConstants.CACHE_SERVICE_CATEGORY + key);
    }

    public void setToL2ServiceCategory(String key, Object value) {
        setToL2(OaConstants.CACHE_SERVICE_CATEGORY + key, value, L2_TTL_LIST, TimeUnit.MINUTES);
    }

    public void evictServiceCategoryCache() {
        serviceCategoryCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_SERVICE_CATEGORY + "*");
    }

    public void evictServiceCategoryCache(Long id) {
        if (id != null) {
            evictL1(serviceCategoryCache, OaConstants.CACHE_SERVICE_CATEGORY + id);
            evictL2(OaConstants.CACHE_SERVICE_CATEGORY + id);
        }
        evictServiceCategoryCache();
    }

    public void evictServiceCategoryCache(String keyword) {
        if (keyword != null) {
            evictL1(serviceCategoryCache, OaConstants.CACHE_SERVICE_CATEGORY + keyword);
            evictL2(OaConstants.CACHE_SERVICE_CATEGORY + keyword);
        }
        evictServiceCategoryCache();
    }

    // ============== 服务专题缓存快捷方法 ==============

    public Object getWorkSpecialFromL1(String key) {
        return getFromL1(platformListCache, key);
    }

    public void setWorkSpecialListToL1(String key, Object value) {
        setToL1(platformListCache, key, value, L1_TTL_PLATFORM_LIST);
    }

    public void setWorkSpecialToL1(String key, Object value) {
        setToL1(platformListCache, key, value, L1_TTL_PLATFORM_LIST);
    }

    public void evictWorkSpecialCache() {
        platformListCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_PLATFORM_LIST + "*");
    }

    public void evictWorkSpecialCache(Long id) {
        if (id != null) {
            evictL1(platformListCache, OaConstants.CACHE_PLATFORM_LIST + id);
            evictL2(OaConstants.CACHE_PLATFORM_LIST + id);
        }
        evictWorkSpecialCache();
    }

    public void evictWorkSpecialCache(String keyword) {
        if (keyword != null) {
            evictL1(platformListCache, OaConstants.CACHE_PLATFORM_LIST + keyword);
            evictL2(OaConstants.CACHE_PLATFORM_LIST + keyword);
        }
        evictWorkSpecialCache();
    }

    public Object getPlatformFromL1(String key) {
        return getFromL1(platformListCache, key);
    }

    public void setPlatformToL1(String key, Object value) {
        setToL1(platformListCache, key, value, L1_TTL_PLATFORM_LIST);
    }

    public Object getFromL2Platform(String key) {
        return getFromL2(OaConstants.CACHE_PLATFORM_LIST + key);
    }

    public Object getFromL2PlatformDetail(String key) {
        return getFromL2(OaConstants.CACHE_PLATFORM_DETAIL + key);
    }

    public void setToL2Platform(String key, Object value) {
        setToL2(OaConstants.CACHE_PLATFORM_LIST + key, value, L2_TTL_LIST, TimeUnit.MINUTES);
    }

    public void setToL2PlatformDetail(String key, Object value) {
        setToL2(OaConstants.CACHE_PLATFORM_DETAIL + key, value, L2_TTL_DETAIL, TimeUnit.MINUTES);
    }

    public void evictPlatformCache() {
        platformListCache.invalidateAll();
        platformDetailCache.invalidateAll();
        evictL2ByPattern(OaConstants.CACHE_PLATFORM_LIST + "*");
        evictL2ByPattern(OaConstants.CACHE_PLATFORM_DETAIL + "*");
    }

    public void evictPlatformCache(Long id) {
        if (id != null) {
            evictL1(platformListCache, OaConstants.CACHE_PLATFORM_LIST + id);
            evictL2(OaConstants.CACHE_PLATFORM_LIST + id);
        }
        evictPlatformCache();
    }

    public void evictPlatformCache(String keyword) {
        if (keyword != null) {
            evictL1(platformListCache, OaConstants.CACHE_PLATFORM_LIST + keyword);
            evictL2(OaConstants.CACHE_PLATFORM_LIST + keyword);
        }
        evictPlatformCache();
    }
}