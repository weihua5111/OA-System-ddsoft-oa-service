package org.flowengine.search.domain.repository.searchtrending;

import org.flowengine.search.domain.model.searchtrending.aggregate.SearchTrending;

import java.util.List;

/**
 * 热门搜索仓储接口
 *
 * @author 陈伟华
 */
public interface SearchTrendingRepository {

    /**
     * 根据ID查询
     */
    SearchTrending findById(String id);

    /**
     * 根据关键词查询
     */
    SearchTrending findByKeyword(String keyword);

    /**
     * 查询热门搜索列表
     */
    List<SearchTrending> findHotList(int limit);

    /**
     * 保存
     */
    String save(SearchTrending trending);

    /**
     * 删除
     */
    boolean delete(String id);

    /**
     * 增加搜索次数
     */
    int incrementSearchCount(String keyword);
}
