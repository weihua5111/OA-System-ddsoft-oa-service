package org.flowengine.search.domain.repository.searchhistory;

import org.flowengine.search.domain.model.searchhistory.aggregate.SearchHistory;

import java.util.List;

/**
 * 搜索历史仓储接口
 *
 * @author 陈伟华
 */
public interface SearchHistoryRepository {

    /**
     * 根据ID查询
     */
    SearchHistory findById(String id);

    /**
     * 根据用户ID查询搜索历史
     */
    List<SearchHistory> findByUserId(String userId, int limit);

    /**
     * 保存
     */
    String save(SearchHistory history);

    /**
     * 删除
     */
    boolean delete(String id);

    /**
     * 清理用户旧历史
     */
    void cleanupOldHistory(String userId, int keepCount);
}
