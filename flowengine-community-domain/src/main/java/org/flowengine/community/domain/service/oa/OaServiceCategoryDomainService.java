package org.flowengine.community.domain.service.oa;

import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Map;

/**
 * 服务分类管理服务接口（Domain Service）
 *
 */
public interface OaServiceCategoryDomainService {

    PageResult<Object> findCategoryPage(String keyword, Integer status, String parentId, int pageNo, int pageSize);

    List<Object> findCategoryTree();

    Object findCategoryById(String id);

    List<Object> findByParentId(String parentId);

    String createCategory(Map<String, Object> data, String userId);

    void updateCategory(Map<String, Object> data, String userId);

    void deleteCategory(String id, String userId);

    void updateCategoryStatus(String id, String status);

    Map<String, Object> getCategoryStat();
}
