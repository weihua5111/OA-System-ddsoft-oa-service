package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaFormTemplateDomainService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA表单模板服务 - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaFormTemplateService {

    private final OaFormTemplateDomainService domainService;

    public IPage<Object> findPublicTemplatePage(String keyword, String categoryId,
                                                  String templateType, int pageNo, int pageSize) {
        return domainService.findPublicTemplatePage(keyword, categoryId, templateType, pageNo, pageSize);
    }

    public List<Object> findRecommendList() {
        return domainService.findRecommendList();
    }

    public IPage<Object> findMyTemplatePage(String userId, String keyword,
                                             String templateType, int pageNo, int pageSize) {
        return domainService.findMyTemplatePage(userId, keyword, templateType, pageNo, pageSize);
    }

    public Object findTemplateDetail(String id) {
        return domainService.findTemplateDetail(id);
    }

    public String createTemplate(Map<String, Object> data, String userId) {
        return domainService.createTemplate(data, userId);
    }

    public void updateTemplate(String id, Map<String, Object> data, String userId) {
        domainService.updateTemplate(id, data, userId);
    }

    public void publishTemplate(String id, String userId) {
        domainService.publishTemplate(id, userId);
    }

    public void deleteTemplate(String id, String userId) {
        domainService.deleteTemplate(id, userId);
    }

    public void useTemplate(String id) {
        domainService.useTemplate(id);
    }

    public List<Object> findCategoryList() {
        return domainService.findCategoryList();
    }

    public String createCategory(Map<String, Object> data, String userId) {
        return domainService.createCategory(data, userId);
    }

    public void updateCategory(String id, Map<String, Object> data, String userId) {
        domainService.updateCategory(id, data, userId);
    }

    public void deleteCategory(String id, String userId) {
        domainService.deleteCategory(id, userId);
    }
}
