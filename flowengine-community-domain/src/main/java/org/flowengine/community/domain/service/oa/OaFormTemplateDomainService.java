package org.flowengine.community.domain.service.oa;

import org.flowengine.domain.model.common.PageResult;

import java.util.List;
import java.util.Map;

/**
 * OA表单模板服务接口（Domain Service）
 *
 */
public interface OaFormTemplateDomainService {

    PageResult<Object> findPublicTemplatePage(String keyword, String categoryId, String templateType, int pageNo, int pageSize);

    List<Object> findRecommendList();

    PageResult<Object> findMyTemplatePage(String userId, String keyword, String templateType, int pageNo, int pageSize);

    Object findTemplateDetail(String id);

    String createTemplate(Map<String, Object> data, String userId);

    void updateTemplate(String id, Map<String, Object> data, String userId);

    void publishTemplate(String id, String userId);

    void deleteTemplate(String id, String userId);

    void useTemplate(String id);

    List<Object> findCategoryList();

    String createCategory(Map<String, Object> data, String userId);

    void updateCategory(String id, Map<String, Object> data, String userId);

    void deleteCategory(String id, String userId);
}
