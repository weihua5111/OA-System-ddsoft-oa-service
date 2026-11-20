package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.Notify;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 20261116-chenweihua：通知仓储（ct 重构 T0-07，mergeKey 批量预加载防 N+1）
 */
public interface NotifyRepository {

    Long save(Notify notify);

    /** 批量判重：返回已存在的 mergeKey 集合（一次查询） */
    Set<String> existingMergeKeys(Collection<String> mergeKeys);

    List<Notify> findUnreadByUser(Long userId, int limit);

    int markRead(Long notifyId, Long userId);
}