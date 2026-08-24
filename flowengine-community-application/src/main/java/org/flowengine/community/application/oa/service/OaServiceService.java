package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaServiceDomainService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 服务管理 Service - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaServiceService {

    private final OaServiceDomainService domainService;

    public IPage<Object> findServicePage(String keyword, Integer status, String type, String level,
                                          String categoryId, Integer isRecommend, Integer isHot,
                                          Integer isNew, Integer isFree, int pageNo, int pageSize) {
        return domainService.findServicePage(keyword, status, type, level, categoryId,
                isRecommend, isHot, isNew, isFree, pageNo, pageSize);
    }

    public Object findServiceById(String id) {
        return domainService.findServiceById(id);
    }

    public Map<String, Object> findServiceDetailWithContent(String id) {
        return domainService.findServiceDetailWithContent(id);
    }

    public List<Object> findServiceDetails(String serviceId) {
        return domainService.findServiceDetails(serviceId);
    }

    public List<Object> findRecommendServices(int limit) {
        return domainService.findRecommendServices(limit);
    }

    public List<Object> findHotServices(int limit) {
        return domainService.findHotServices(limit);
    }

    public List<Object> findNewServices(int limit) {
        return domainService.findNewServices(limit);
    }

    public String createService(Map<String, Object> data, String userId) {
        return domainService.createService(data, userId);
    }

    public void updateService(Map<String, Object> data, String userId) {
        domainService.updateService(data, userId);
    }

    public void deleteService(String id, String userId) {
        domainService.deleteService(id, userId);
    }

    public void updateServiceStatus(String id, Integer status) {
        domainService.updateServiceStatus(id, status);
    }

    public void incrementViewCount(String id) {
        domainService.incrementViewCount(id);
    }

    public void incrementUseCount(String id) {
        domainService.incrementUseCount(id);
    }

    public void favoriteService(String id) {
        domainService.favoriteService(id);
    }

    public void unfavoriteService(String id) {
        domainService.unfavoriteService(id);
    }

    public Map<String, Object> getServiceStat(String categoryId) {
        return domainService.getServiceStat(categoryId);
    }

    public String addServiceDetail(Map<String, Object> data, String userId) {
        return domainService.addServiceDetail(data, userId);
    }

    public void updateServiceDetail(Map<String, Object> data, String userId) {
        domainService.updateServiceDetail(data, userId);
    }

    public void deleteServiceDetail(String id) {
        domainService.deleteServiceDetail(id);
    }
}
