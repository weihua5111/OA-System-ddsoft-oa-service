package org.flowengine.search.domain.repository.searchfavorite;

import org.flowengine.search.domain.model.searchfavorite.aggregate.SearchFavorite;

import java.util.List;

/**
 * 搜索收藏仓储接口
 *
 * @author 陈伟华
 */
public interface SearchFavoriteRepository {

    /**
     * 根据ID查询
     */
    SearchFavorite findById(String id);

    /**
     * 根据用户ID查询收藏
     */
    List<SearchFavorite> findByUserId(String userId);

    /**
     * 根据来源查询
     */
    SearchFavorite findBySource(String userId, String sourceModule, String sourceId);

    /**
     * 保存
     */
    String save(SearchFavorite favorite);

    /**
     * 删除
     */
    boolean delete(String id);
}
