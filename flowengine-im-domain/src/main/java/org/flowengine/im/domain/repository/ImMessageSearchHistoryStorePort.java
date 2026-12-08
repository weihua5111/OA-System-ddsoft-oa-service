package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImMessageSearchHistory;

import java.util.List;

/** 搜索历史存储端口。 */
public interface ImMessageSearchHistoryStorePort {
    int upsert(ImMessageSearchHistory history);
    List<ImMessageSearchHistory> selectByUserId(String userId, int limit);
    List<String> suggestKeywords(String userId, String prefix, int limit);
    int deleteByUserId(String userId);
    ImMessageSearchHistory create();
    ImMessageSearchHistory createHistory(String id, String userId, String keyword, Integer searchCount, java.time.LocalDateTime lastSearchTime, java.time.LocalDateTime createTime);
}
