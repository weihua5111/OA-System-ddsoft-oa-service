package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.subscription.WfFavorite;
import org.flowengine.workflow.domain.repository.WfFavoriteRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 收藏流程应用服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FavoriteProcessApplicationService {

    private static final String TYPE_PROCESS_DEF = "PROCESS_DEF";
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_REMOVED = "REMOVED";

    private final WfFavoriteRepository wfFavoriteRepository;

    @Transactional(rollbackFor = Exception.class)
    public void favorite(String userId, String procKey) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        if (procKey == null || procKey.isBlank()) {
            throw new IllegalArgumentException("流程Key不能为空");
        }
        WfFavorite existing = wfFavoriteRepository.findByUserAndTarget(userId, TYPE_PROCESS_DEF, procKey, null, null);
        if (existing != null) {
            existing.setStatus(STATUS_ACTIVE);
            existing.setDelFlag(0);
            existing.setFavoriteTime(LocalDateTime.now());
            existing.setRemoveTime(null);
            wfFavoriteRepository.update(existing);
            return;
        }
        WfFavorite favorite = new WfFavorite();
        favorite.setFavoriteId(UUID.randomUUID().toString().replace("-", ""));
        favorite.setFavoriteType(TYPE_PROCESS_DEF);
        favorite.setProcKey(procKey);
        favorite.setUserId(userId);
        favorite.setFolderName("默认收藏夹");
        favorite.setStatus(STATUS_ACTIVE);
        favorite.setFavoriteTime(LocalDateTime.now());
        favorite.setCreateTime(LocalDateTime.now());
        favorite.setDelFlag(0);
        wfFavoriteRepository.save(favorite);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelFavorite(String userId, String procKey) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        if (procKey == null || procKey.isBlank()) {
            throw new IllegalArgumentException("流程Key不能为空");
        }
        WfFavorite existing = wfFavoriteRepository.findByUserAndTarget(userId, TYPE_PROCESS_DEF, procKey, null, null);
        if (existing == null) {
            return;
        }
        existing.setStatus(STATUS_REMOVED);
        existing.setDelFlag(1);
        existing.setRemoveTime(LocalDateTime.now());
        wfFavoriteRepository.update(existing);
    }

    public Map<String, Object> getFavoriteList(String userId, String keyword, Integer page, Integer size) {
        int pageNo = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? 20 : size;
        List<WfFavorite> records = wfFavoriteRepository.findPageByUser(
                userId, TYPE_PROCESS_DEF, STATUS_ACTIVE, keyword, pageNo, pageSize);
        long total = wfFavoriteRepository.countByUser(userId, TYPE_PROCESS_DEF, STATUS_ACTIVE, keyword);
        Map<String, Object> result = new HashMap<>();
        result.put("list", records);
        result.put("total", total);
        result.put("page", pageNo);
        result.put("size", pageSize);
        return result;
    }

    public boolean isFavorite(String userId, String procKey) {
        if (userId == null || userId.isBlank() || procKey == null || procKey.isBlank()) {
            return false;
        }
        return wfFavoriteRepository.findByUserAndTarget(userId, TYPE_PROCESS_DEF, procKey, null, STATUS_ACTIVE) != null;
    }

    public long getFavoriteCount(String userId) {
        if (userId == null || userId.isBlank()) {
            return 0;
        }
        return wfFavoriteRepository.countByUser(userId, TYPE_PROCESS_DEF, STATUS_ACTIVE, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchFavorite(String userId, List<String> procKeys) {
        int count = 0;
        if (procKeys != null) {
            for (String procKey : procKeys) {
                favorite(userId, procKey);
                count++;
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("count", count);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> batchCancelFavorite(String userId, List<String> procKeys) {
        int count = 0;
        if (procKeys != null) {
            for (String procKey : procKeys) {
                cancelFavorite(userId, procKey);
                count++;
            }
        }
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("count", count);
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void topFavorite(String userId, String procKey) {
        WfFavorite existing = wfFavoriteRepository.findByUserAndTarget(userId, TYPE_PROCESS_DEF, procKey, null, null);
        if (existing == null) {
            throw new WorkflowBusinessException("收藏不存在，无法置顶");
        }
        existing.setStatus(STATUS_ACTIVE);
        existing.setDelFlag(0);
        existing.setFavoriteTime(LocalDateTime.now());
        existing.setRemoveTime(null);
        wfFavoriteRepository.update(existing);
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sortFavorite(String userId, List<String> procKeys) {
        if (procKeys == null || procKeys.isEmpty()) {
            return Map.of("success", true, "count", 0);
        }

        // 表结构没有独立排序字段，使用 favoriteTime 倒序兼容旧端排序语义。
        LocalDateTime anchor = LocalDateTime.now().plusSeconds(procKeys.size());
        int updated = 0;

        // 原本逐个 selectByUserAndTarget 会随条目数线性打库。用户收藏量本身有限，
        // 改为一次取回该用户的有效收藏，再按 procKey 建索引。
        // 匹配条件与 selectByUserAndTarget(userId, TYPE_PROCESS_DEF, procKey, null, STATUS_ACTIVE) 一致：
        // 只取流程定义类（inst_id 为空）且状态为 ACTIVE 的行。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        Map<String, WfFavorite> favoritesByProcKey = loadProcessFavoritesByProcKey(userId);

        for (int i = 0; i < procKeys.size(); i++) {
            String procKey = procKeys.get(i);
            WfFavorite existing = favoritesByProcKey.get(procKey);
            if (existing == null) {
                continue;
            }
            existing.setFavoriteTime(anchor.minusSeconds(i));
            wfFavoriteRepository.update(existing);
            updated++;
        }
        return Map.of("success", true, "count", updated);
    }

    /**
     * 取该用户收藏的流程定义，按 procKey 建索引。
     * <p>
     * 同一 procKey 出现多条时取第一条：与原先单条查询的 LIMIT 1 语义相同。
     *
     * @param userId 用户ID
     * @return procKey -> 收藏记录
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private Map<String, WfFavorite> loadProcessFavoritesByProcKey(String userId) {
        List<WfFavorite> favorites = wfFavoriteRepository.findByUserIdAndStatus(userId, STATUS_ACTIVE);
        Map<String, WfFavorite> byProcKey = new HashMap<>();
        if (favorites == null || favorites.isEmpty()) {
            return byProcKey;
        }
        for (WfFavorite po : favorites) {
            if (po == null || po.getProcKey() == null || po.getInstId() != null) {
                continue;
            }
            if (!TYPE_PROCESS_DEF.equals(po.getFavoriteType())) {
                continue;
            }
            byProcKey.putIfAbsent(po.getProcKey(), po);
        }
        return byProcKey;
    }
}
