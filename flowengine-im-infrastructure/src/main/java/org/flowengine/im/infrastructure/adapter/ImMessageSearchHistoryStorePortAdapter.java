package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImMessageSearchHistory;
import org.flowengine.im.domain.repository.ImMessageSearchHistoryStorePort;
import org.flowengine.im.infrastructure.mapper.ImMessageSearchHistoryMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageSearchHistoryPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 搜索历史端口适配器。 */
@Repository
@RequiredArgsConstructor
public class ImMessageSearchHistoryStorePortAdapter implements ImMessageSearchHistoryStorePort {
    private final ImMessageSearchHistoryMapper mapper;

    @Override public int upsert(ImMessageSearchHistory history) { return mapper.upsert((ImMessageSearchHistoryPO) history); }
    @Override public List<ImMessageSearchHistory> selectByUserId(String userId, int limit) {
        return mapper.selectByUserId(userId, limit).stream().map(r -> (ImMessageSearchHistory) r).toList();
    }
    @Override public List<String> suggestKeywords(String userId, String prefix, int limit) { return mapper.suggestKeywords(userId, prefix, limit); }
    @Override public int deleteByUserId(String userId) { return mapper.deleteByUserId(userId); }
    @Override public ImMessageSearchHistory create() { return new ImMessageSearchHistoryPO(); }
    @Override public ImMessageSearchHistory createHistory(String id, String userId, String keyword, Integer searchCount, java.time.LocalDateTime lastSearchTime, java.time.LocalDateTime createTime) {
        ImMessageSearchHistoryPO po = new ImMessageSearchHistoryPO();
        po.setId(id); po.setUserId(userId); po.setKeyword(keyword); po.setSearchCount(searchCount); po.setLastSearchTime(lastSearchTime); po.setCreateTime(createTime);
        return po;
    }
}
