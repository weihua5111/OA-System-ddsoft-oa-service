package org.flowengine.search.domain.repository.searchshare;

import org.flowengine.search.domain.model.searchshare.aggregate.SearchShare;

import java.util.List;

/**
 * 搜索分享仓储接口
 *
 * @author 陈伟华
 */
public interface SearchShareRepository {

    /**
     * 根据ID查询
     */
    SearchShare findById(String id);

    /**
     * 根据分享人查询分享列表
     */
    List<SearchShare> findByShareUserId(String shareUserId);

    /**
     * 根据接收人查询分享列表
     */
    List<SearchShare> findByReceiveUserId(String receiveUserId);

    /**
     * 保存
     */
    String save(SearchShare share);

    /**
     * 删除
     */
    boolean delete(String id);
}
