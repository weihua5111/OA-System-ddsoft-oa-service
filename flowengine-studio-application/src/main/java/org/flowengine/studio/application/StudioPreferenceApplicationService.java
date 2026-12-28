package org.flowengine.studio.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.studio.domain.model.entity.StudioProjectPreference;
import org.flowengine.studio.domain.model.entity.StudioUserPreference;
import org.flowengine.studio.domain.repository.StudioProjectPreferenceRepository;
import org.flowengine.studio.domain.repository.StudioUserPreferenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Studio 用户/项目偏好应用服务（文档 35 §3.2.4）
 * <p>
 * 偏好按 key-value 存储：value 统一存 JSON 文本，读写整条不拆分。
 * 批量写为增量语义：仅覆盖请求中出现且非 null 的键，其余保持不变（文档 35 §3.3.1/3.3.2）。
 * <p>
 * 4.1 Redis 缓存（文档 35 §6.2）：用户/项目偏好整体缓存于 Redis，TTL 1 小时；
 * 读走缓存、miss 回填，写成功后（事务提交后）失效缓存，保证下次读取拿最新数据。
 * Redis 任何异常均静默降级直查库，缓存故障不影响主功能。
 * <p>
 * 缓存一致性说明（：当前采用 cache-aside（读回填 + 写失效），
 * 单一实例下写后失效即可保证最终一致。多实例部署时，「写实例 A → 失效 A 节点缓存」只清本节点，
 * 其他实例的旧缓存依赖 TTL（1 小时）自然过期，期间可能读到旧值 —— 属已知取舍，
 * 方案文档 35 明确暂不引入 Redis Pub/Sub 清理 / 双删等机制；如未来多实例上线，
 * 最简升级路径为「写时广播删除事件」或「改读主库 + 短 TTL」，本方法族无需改动。
 *
 * 开发日期：2026-09-30 / 2026-10-01
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class StudioPreferenceApplicationService {

    private static final int MAX_KEY_LEN = 100;
    private static final int MAX_VALUE_CHARS = 16 * 1024;
    private static final int MAX_BATCH_KEYS = 100;

    /** 用户偏好缓存 key 前缀（4.1：文档 35 §6.2） */
    private static final String USER_PREF_CACHE_PREFIX = "studio:pref:user:";
    /** 项目偏好缓存 key 前缀（4.1：文档 35 §6.2） */
    private static final String PROJECT_PREF_CACHE_PREFIX = "studio:pref:project:";
    /** 偏好缓存 TTL：1 小时（文档 35 §6.2） */
    private static final long CACHE_TTL_HOURS = 1L;

    private final StudioUserPreferenceRepository studioUserPreferenceRepository;
    private final StudioProjectPreferenceRepository studioProjectPreferenceRepository;
    private final StudioAccessGuard studioAccessGuard;

    /** 读取当前用户全部偏好，返回 键 -> 值（JSON 文本）；优先命中 Redis 缓存（4.1） */
    public Map<String, String> listUserPreferences() {
        Long userId = currentUserId();
        String cacheKey = USER_PREF_CACHE_PREFIX + userId;
        Map<String, String> cached = readCache(cacheKey);
        if (cached != null) {
            return cached;
        }
        Map<String, String> map = new HashMap<>();
        for (StudioUserPreference row : studioUserPreferenceRepository.selectListByUser(userId)) {
            map.put(row.getPreferenceKey(), row.getPreferenceValue());
        }
        // miss 回填，避免每次都穿透到库；空结果也回填，TTL 到期自然重建
        writeCache(cacheKey, map);
        return map;
    }

    /**
     * 增量保存当前用户偏好。
     * 值为 null 表示删除该键（恢复默认），非 null 表示覆盖。
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveUserPreferences(Map<String, String> prefs) {
        Long userId = currentUserId();
        String userIdStr = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();
        List<StudioUserPreference> rows = new ArrayList<>();
        for (Map.Entry<String, String> e : collectSaves(prefs,
                key -> studioUserPreferenceRepository.deleteByUserAndKey(userId, key))) {
            rows.add(new StudioUserPreference()
                    .setUserId(userId)
                    .setPreferenceKey(e.getKey())
                    .setPreferenceValue(e.getValue())
                    .setCreateBy(userIdStr)
                    .setCreateTime(now)
                    .setUpdateBy(userIdStr)
                    .setDelFlag("0"));
        }
        if (!rows.isEmpty()) {
            studioUserPreferenceRepository.saveBatch(rows);
        }
        // 4.1 写成功后（事务提交后）失效缓存，下次读取重建最新偏好
        evictCacheAfterCommit(USER_PREF_CACHE_PREFIX + userId);
    }

    /** 删除单条用户偏好（恢复默认值） */
    public void deleteUserPreference(String key) {
        String normalized = normalizeKey(key);
        Long userId = currentUserId();
        studioUserPreferenceRepository.deleteByUserAndKey(userId, normalized);
        // 4.1 删除后失效缓存（有外层事务时延至提交后）
        evictCacheAfterCommit(USER_PREF_CACHE_PREFIX + userId);
    }

    /** 读取项目级偏好，返回 键 -> 值（JSON 文本）；优先命中 Redis 缓存（4.1） */
    public Map<String, String> listProjectPreferences(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        // R2-F-22：项目偏好读取经 StudioAccessGuard 校验项目归属
        studioAccessGuard.assertAccessible(projectId);
        String cacheKey = PROJECT_PREF_CACHE_PREFIX + projectId;
        Map<String, String> cached = readCache(cacheKey);
        if (cached != null) {
            return cached;
        }
        Map<String, String> map = new HashMap<>();
        for (StudioProjectPreference row : studioProjectPreferenceRepository.selectListByProject(projectId)) {
            map.put(row.getPreferenceKey(), row.getPreferenceValue());
        }
        // miss 回填，避免每次都穿透到库；空结果也回填，TTL 到期自然重建
        writeCache(cacheKey, map);
        return map;
    }

    /** 批量写入项目级偏好（增量语义，null 值删除） */
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveProjectPreferences(Long projectId, Map<String, String> prefs) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        // R2-F-22：项目偏好写入经 StudioAccessGuard 校验项目归属，禁止枚举 projectId 覆盖他人偏好
        studioAccessGuard.assertAccessible(projectId);
        Long userId = currentUserId();
        String userIdStr = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();
        List<StudioProjectPreference> rows = new ArrayList<>();
        for (Map.Entry<String, String> e : collectSaves(prefs,
                key -> studioProjectPreferenceRepository.deleteByProjectAndKey(projectId, key))) {
            rows.add(new StudioProjectPreference()
                    .setProjectId(projectId)
                    .setPreferenceKey(e.getKey())
                    .setPreferenceValue(e.getValue())
                    .setCreateBy(userIdStr)
                    .setCreateTime(now)
                    .setUpdateBy(userIdStr)
                    .setDelFlag("0"));
        }
        if (!rows.isEmpty()) {
            studioProjectPreferenceRepository.saveBatch(rows);
        }
        // 4.1 写成功后（事务提交后）失效缓存，下次读取重建最新偏好
        evictCacheAfterCommit(PROJECT_PREF_CACHE_PREFIX + projectId);
    }

    /**
     * 校验并归一化整批偏好，返回待写入项；值为 null 的键交给 deleteAction 删除，不进返回列表。
     * <p>
     * 20261219-chenweihua：先全量校验再落库——原先边校验边写，任一键非法时前面的键已经删掉/写过，
     * 只靠外层事务回滚兜底；单测直调本方法时没有事务，删除已经真实发生。
     * <p>
     * 键按归一化结果去重、重复键以最后一次出现为准：多值 upsert 遇到同批重复键会被 PG 拒绝
     * （ON CONFLICT DO UPDATE cannot affect row a second time），而逐键单条写入时是「后者覆盖前者」。
     */
    private List<Map.Entry<String, String>> collectSaves(Map<String, String> prefs,
                                                        Consumer<String> deleteAction) {
        if (prefs == null || prefs.isEmpty()) {
            return List.of();
        }
        if (prefs.size() > MAX_BATCH_KEYS) {
            throw new ServiceException("单次批量写入不能超过 " + MAX_BATCH_KEYS + " 个偏好键");
        }
        Map<String, String> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : prefs.entrySet()) {
            String key = normalizeKey(e.getKey());
            if (e.getValue() != null) {
                checkValueSize(e.getValue());
            }
            normalized.put(key, e.getValue());
        }
        List<Map.Entry<String, String>> saves = new ArrayList<>();
        for (Map.Entry<String, String> e : normalized.entrySet()) {
            if (e.getValue() == null) {
                deleteAction.accept(e.getKey());
            } else {
                saves.add(e);
            }
        }
        return saves;
    }

    private Long currentUserId() {
        // LoginHelper.getUserId 自带登录标识兜底解析，避免把空用户 ID 写入业务表
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("未登录用户无法读写偏好");
        }
        return userId;
    }

    private String normalizeKey(String key) {
        if (key == null || key.isBlank()) {
            throw new ServiceException("偏好键不能为空");
        }
        String trimmed = key.trim();
        if (trimmed.length() > MAX_KEY_LEN) {
            throw new ServiceException("偏好键不能超过 " + MAX_KEY_LEN + " 字符");
        }
        return trimmed;
    }

    private void checkValueSize(String value) {
        if (value.length() > MAX_VALUE_CHARS) {
            throw new ServiceException("偏好值过大");
        }
    }

    /**
     * 读偏好缓存（4.1）：命中返回 Map，未命中或 Redis 异常返回 null（降级直查库）。
     * 兼容 Redisson 反序列化出的 LinkedHashMap（JSON 扁平 map），逐键校验类型后再回填。
     */
    @SuppressWarnings("unchecked")
    private Map<String, String> readCache(String cacheKey) {
        try {
            Object value = RedisUtils.getCacheObject(cacheKey);
            if (value instanceof Map<?, ?> raw) {
                Map<String, String> result = new HashMap<>();
                for (Map.Entry<?, ?> e : raw.entrySet()) {
                    if (e.getKey() instanceof String k && e.getValue() instanceof String v) {
                        result.put(k, v);
                    }
                }
                return result;
            }
        } catch (RuntimeException e) {
            // 缓存不可用（连接失败/序列化异常等）时静默降级，不阻断主功能
            log.warn("Studio偏好缓存读取失败，降级直查库, key={}: {}", cacheKey, e.getMessage());
        }
        return null;
    }

    /** 写偏好缓存（4.1）：TTL 1 小时，写入异常仅告警不影响主流程 */
    private void writeCache(String cacheKey, Map<String, String> map) {
        try {
            RedisUtils.setCacheObject(cacheKey, map, CACHE_TTL_HOURS, TimeUnit.HOURS);
        } catch (RuntimeException e) {
            log.warn("Studio偏好缓存写入失败，忽略, key={}: {}", cacheKey, e.getMessage());
        }
    }

    /** 失效偏好缓存（4.1）：写/删成功后调用，保证下次读取拿到最新库数据 */
    private void evictCache(String cacheKey) {
        try {
            RedisUtils.deleteObject(cacheKey);
        } catch (RuntimeException e) {
            log.warn("Studio偏好缓存删除失败，忽略, key={}: {}", cacheKey, e.getMessage());
        }
    }

    // ===================== 显式身份入口（AI Action 审批后以申请人身份执行） =====================

    /** 显式身份读取用户偏好（按租户+用户隔离缓存）。 */
    public Map<String, String> listUserPreferencesOwned(String tenantId, Long userId) {
        requireIdentity(tenantId, userId);
        String cacheKey = ownedUserCacheKey(tenantId, userId);
        Map<String, String> cached = readCache(cacheKey);
        if (cached != null) {
            return cached;
        }
        Map<String, String> map = new HashMap<>();
        for (StudioUserPreference row : studioUserPreferenceRepository.selectListByUser(userId)) {
            map.put(row.getPreferenceKey(), row.getPreferenceValue());
        }
        writeCache(cacheKey, map);
        return map;
    }

    /** 显式身份增量保存用户偏好（值为 null 删除该键）。 */
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveUserPreferencesOwned(String tenantId, Long userId, Map<String, String> prefs) {
        requireIdentity(tenantId, userId);
        String userIdStr = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();
        List<StudioUserPreference> rows = new ArrayList<>();
        for (Map.Entry<String, String> e : collectSaves(prefs,
                key -> studioUserPreferenceRepository.deleteByUserAndKey(userId, key))) {
            rows.add(new StudioUserPreference()
                    .setUserId(userId)
                    .setPreferenceKey(e.getKey())
                    .setPreferenceValue(e.getValue())
                    .setCreateBy(userIdStr)
                    .setCreateTime(now)
                    .setUpdateBy(userIdStr)
                    .setDelFlag("0"));
        }
        if (!rows.isEmpty()) {
            studioUserPreferenceRepository.saveBatch(rows);
        }
        evictCacheAfterCommit(ownedUserCacheKey(tenantId, userId));
    }

    /** 显式身份读取项目偏好。 */
    public Map<String, String> listProjectPreferencesOwned(String tenantId, Long userId, boolean admin,
                                                           Long projectId) {
        requireIdentity(tenantId, userId);
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        String cacheKey = ownedProjectCacheKey(tenantId, projectId);
        Map<String, String> cached = readCache(cacheKey);
        if (cached != null) {
            return cached;
        }
        Map<String, String> map = new HashMap<>();
        for (StudioProjectPreference row : studioProjectPreferenceRepository.selectListByProject(projectId)) {
            map.put(row.getPreferenceKey(), row.getPreferenceValue());
        }
        writeCache(cacheKey, map);
        return map;
    }

    /** 显式身份增量保存项目偏好（值为 null 删除该键）。 */
    @Transactional(rollbackFor = Exception.class)
    public void batchSaveProjectPreferencesOwned(String tenantId, Long userId, boolean admin, Long projectId,
                                                 Map<String, String> prefs) {
        requireIdentity(tenantId, userId);
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
        studioAccessGuard.assertAccessibleOwned(projectId, userId, admin);
        String userIdStr = String.valueOf(userId);
        LocalDateTime now = LocalDateTime.now();
        List<StudioProjectPreference> rows = new ArrayList<>();
        for (Map.Entry<String, String> e : collectSaves(prefs,
                key -> studioProjectPreferenceRepository.deleteByProjectAndKey(projectId, key))) {
            rows.add(new StudioProjectPreference()
                    .setProjectId(projectId)
                    .setPreferenceKey(e.getKey())
                    .setPreferenceValue(e.getValue())
                    .setCreateBy(userIdStr)
                    .setCreateTime(now)
                    .setUpdateBy(userIdStr)
                    .setDelFlag("0"));
        }
        if (!rows.isEmpty()) {
            studioProjectPreferenceRepository.saveBatch(rows);
        }
        evictCacheAfterCommit(ownedProjectCacheKey(tenantId, projectId));
    }

    private static void requireIdentity(String tenantId, Long userId) {
        TenantIsolationGuard.requireTenantForRequest(tenantId, "StudioPreferenceApplicationService");
        if (userId == null) {
            throw new ServiceException("缺少当前员工身份");
        }
    }

    /**
     * 20261227-chenweihua：owned 路径（Action Gateway / REST 委派）与经典 GET 必须共用同一缓存 key，
     * 否则写入只失效 owned key、经典读取继续命中旧缓存（TTL 最长 1 小时）。
     * 租户隔离由调用入口的 TenantIsolationGuard.requireTenantForRequest 与 userId/projectId 归属校验保证，
     * 与经典 key 口径一致。
     */
    private static String ownedUserCacheKey(String tenantId, Long userId) {
        return USER_PREF_CACHE_PREFIX + userId;
    }

    private static String ownedProjectCacheKey(String tenantId, Long projectId) {
        return PROJECT_PREF_CACHE_PREFIX + projectId;
    }

    /**
     * 延后到事务提交后失效缓存。
     * <p>
     * 若在事务方法体内同步失效，存在竞态窗口：T1 删缓存（未提交）→ T2 miss 直查库读到旧值并回填 → T1 提交后
     * 缓存长期残留旧值（TTL 内不再刷新）。注册 afterCommit 回调可保证「库已提交新值 → 再删缓存」；
     * 无事务上下文（非事务调用/单测直调）时同步失效，行为不变。
     */
    private void evictCacheAfterCommit(String cacheKey) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evictCache(cacheKey);
                }
            });
        } else {
            evictCache(cacheKey);
        }
    }
}