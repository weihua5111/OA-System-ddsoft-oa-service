package org.flowengine.search.domain.repository.searchindex;

import org.flowengine.search.domain.model.searchindex.aggregate.SearchIndex;

import java.util.List;

/**
 * 搜索索引仓储接口
 *
 * @author 陈伟华
 */
public interface SearchIndexRepository {

    /**
     * 根据ID查询
     */
    SearchIndex findById(String id);

    /**
     * 根据索引名称查询
     */
    SearchIndex findByIndexName(String indexName);

    /**
     * 查询所有启用的索引
     */
    List<SearchIndex> findEnabled();

    /**
     * 查询所有
     */
    List<SearchIndex> findAll();

    /**
     * 保存
     */
    String save(SearchIndex index);

    /**
     * 删除
     */
    boolean delete(String id);
}
