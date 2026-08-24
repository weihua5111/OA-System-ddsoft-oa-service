package org.flowengine.community.domain.service.oa;

/**
 * OA模块缓存服务接口（Domain Service）
 * <p>
 * 抽象多级缓存（L1 Caffeine + L2 Redis）操作能力。
 * 接口定义在 Domain 层，实现位于 Infrastructure 层，
 * Application 层通过此接口使用缓存功能，不直接依赖 Infrastructure。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaCacheService {

    // ==================== 项目缓存快捷方法 ====================

    Object getProjectListFromL1(String key);

    void setProjectListToL1(String key, Object value);

    void evictProjectListCache();

    Object getProjectDetailFromL1(String key);

    void setProjectDetailToL1(String key, Object value);

    void evictProjectDetailCache(String id);

    // ==================== 会议缓存快捷方法 ====================

    Object getMeetingListFromL1(String key);

    void setMeetingListToL1(String key, Object value);

    void evictMeetingListCache();

    Object getMeetingDetailFromL1(String key);

    void setMeetingDetailToL1(String key, Object value);

    void evictMeetingDetailCache(String id);

    // ==================== 通用缓存操作 ====================

    void evictPattern(String pattern);

    String projectListKey(String suffix);

    String projectDetailKey(String id);

    String taskListKey(String suffix);

    // ==================== 任务缓存快捷方法 ====================

    Object getTaskListFromL1(String key);

    void setTaskListToL1(String key, Object value);

    Object getFromL2TaskList(String key);

    void setToL2TaskList(String key, Object value);

    void evictTaskListCache();

    Object getTaskDetailFromL1(String key);

    void setTaskDetailToL1(String key, Object value);

    Object getFromL2TaskDetail(String key);

    void setToL2TaskDetail(String key, Object value);

    void evictTaskDetailCache(String id);

    Object getFromL1TaskList(String key);

    void setToL1TaskList(String key, Object value, int ttlSeconds);

    Object getFromL1TaskStat(String key);

    void setToL1TaskStat(String key, Object value, int ttlSeconds);

    // ==================== 分布式锁 ====================

    boolean tryLock(String lockKey, long waitTime, long leaseTime, java.util.concurrent.TimeUnit unit);

    void unlock(String lockKey);

    // ==================== 任务缓存快捷方法（Impl直接调用） ====================

    Object getWorklistFromL1(String key);

    void setWorklistToL1(String key, Object value);

    void evictWorklistCache();

    Object getContractListFromL1(String key);

    void setContractListToL1(String key, Object value);

    Object getContractDetailFromL1(String key);

    void setContractDetailToL1(String key, Object value);

    void evictContractDetail(String id);

    void evictContractListAll();

    // ==================== 服务专题缓存 ====================

    Object getServiceSpecialFromL1(String key);

    void setServiceSpecialToL1(String key, Object value);

    void evictServiceSpecialCache();

    void evictServiceSpecialCache(Long id);

    void evictServiceSpecialCache(String keyword);

    // ==================== 服务(OA)缓存 ====================

    Object getServiceFromL1(String key);

    void setServiceToL1(String key, Object value);

    Object getFromL2Service(String key);

    Object getFromL2ServiceDetail(String key);

    void setToL2Service(String key, Object value);

    void setToL2ServiceDetail(String key, Object value);

    void evictServiceCache();

    void evictServiceCache(Long id);

    void evictServiceCache(String keyword);

    // ==================== 服务分类缓存 ====================

    Object getServiceCategoryFromL1(String key);

    void setServiceCategoryToL1(String key, Object value);

    Object getFromL2ServiceCategory(String key);

    void setToL2ServiceCategory(String key, Object value);

    void evictServiceCategoryCache();

    void evictServiceCategoryCache(Long id);

    void evictServiceCategoryCache(String keyword);

    // ==================== 服务专题(WorkSpecial)缓存 ====================

    Object getWorkSpecialFromL1(String key);

    void setWorkSpecialListToL1(String key, Object value);

    void setWorkSpecialToL1(String key, Object value);

    void evictWorkSpecialCache();

    void evictWorkSpecialCache(Long id);

    void evictWorkSpecialCache(String keyword);

    // ==================== 平台(Platform)缓存 ====================

    Object getPlatformFromL1(String key);

    void setPlatformToL1(String key, Object value);

    Object getFromL2Platform(String key);

    Object getFromL2PlatformDetail(String key);

    void setToL2Platform(String key, Object value);

    void setToL2PlatformDetail(String key, Object value);

    void evictPlatformCache();

    void evictPlatformCache(Long id);

    void evictPlatformCache(String keyword);

    // ==================== 专题缓存 ====================

    Object getTopicListFromL1(String key);

    void setTopicListToL1(String key, Object value);

    void evictTopicListCache();

    Object getTopicDetailFromL1(String key);

    void setTopicDetailToL1(String key, Object value);

    void evictTopicDetailCache(String id);

    // ==================== 合同缓存扩展 ====================

    void evictContractListCache();

    void evictContractDetailCache(String id);

    // ==================== 通用Key构建 ====================

    String taskDetailKey(String id);

    String taskStatKey(String suffix);

    String meetingListKey(String suffix);

    String meetingDetailKey(String id);

    String meetingRoomKey(String id);

    String worklistKey(String suffix);

    String workorderListKey(String suffix);

    String workorderDetailKey(String id);

    String contractListKey(String suffix);

    String contractDetailKey(String id);

    String topicListKey(String suffix);

    String topicDetailKey(String id);

    String dictKey(String type);

    // ==================== 分布式锁扩展 ====================

    org.redisson.api.RLock getLock(String lockKey);

    // ==================== 通用 L1/L2 工具 ====================

    <T> T getFromL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key);

    void setToL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key, Object value, long ttlSeconds);

    void evictL1(com.github.benmanes.caffeine.cache.Cache<String, Object> cache, String key);

    <T> T getFromL2(String key);

    void setToL2(String key, Object value, long timeout, java.util.concurrent.TimeUnit unit);

    void evictL2(String key);

    void evictL2ByPattern(String pattern);

    void evictL1ByPattern(String pattern);

    void evictProjectCache(String projectId);
}