package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaServiceCategoryDomainService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 服务分类管理 Service - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaServiceCategoryService {

    private final OaServiceCategoryDomainService domainService;

    public IPage<Object> findCategoryPage(String keyword, Integer status, String parentId, int pageNo, int pageSize) {
        return domainService.findCategoryPage(keyword, status, parentId, pageNo, pageSize);
    }

    public List<Object> findCategoryTree() {
        return domainService.findCategoryTree();
    }

    public Object findCategoryById(String id) {
        return domainService.findCategoryById(id);
    }

    public List<Object> findByParentId(String parentId) {
        return domainService.findByParentId(parentId);
    }

    public String createCategory(Map<String, Object> data, String userId) {
        return domainService.createCategory(data, userId);
    }

    public void updateCategory(Map<String, Object> data, String userId) {
        if (data.containsKey("id")) {
            domainService.updateCategory(data, userId);
        }
    }

    public void deleteCategory(String id, String userId) {
        domainService.deleteCategory(id, userId);
    }

    public void updateCategoryStatus(String id, String status) {
        domainService.updateCategoryStatus(id, status);
    }

    public Map<String, Object> getCategoryStat() {
        return domainService.getCategoryStat();
    }
}
