package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;
import java.util.Map;

/**
 * OA表单模板服务接口（Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaFormTemplateDomainService {

    IPage<Object> findPublicTemplatePage(String keyword, String categoryId, String templateType, int pageNo, int pageSize);

    List<Object> findRecommendList();

    IPage<Object> findMyTemplatePage(String userId, String keyword, String templateType, int pageNo, int pageSize);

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
