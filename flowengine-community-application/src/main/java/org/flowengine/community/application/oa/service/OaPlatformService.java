package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaPlatformDomainService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 平台管理 Service - 应用层门面，委托给 DomainService
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaPlatformService {

    private final OaPlatformDomainService domainService;

    public IPage<Object> findPlatformPage(String keyword, Integer status, String type, String level,
                                          String deployMode, String categoryId, String ownerDeptId,
                                          Integer isRecommend, Integer isHot, int pageNo, int pageSize) {
        return domainService.findPlatformPage(keyword, status, type, level, deployMode,
                categoryId, ownerDeptId, isRecommend, isHot, pageNo, pageSize);
    }

    public Object findPlatformById(String id) {
        return domainService.findPlatformById(id);
    }

    public Map<String, Object> findPlatformDetailWithContent(String id) {
        return domainService.findPlatformDetailWithContent(id);
    }

    public List<Object> findPlatformDetails(String platformId) {
        return domainService.findPlatformDetails(platformId);
    }

    public List<Object> findRecommendPlatforms(int limit) {
        return domainService.findRecommendPlatforms(limit);
    }

    public List<Object> findHotPlatforms(int limit) {
        return domainService.findHotPlatforms(limit);
    }

    public String createPlatform(Map<String, Object> data, String userId) {
        return domainService.createPlatform(data, userId);
    }

    public void updatePlatform(Map<String, Object> data, String userId) {
        domainService.updatePlatform(data, userId);
    }

    public void deletePlatform(String id, String userId) {
        domainService.deletePlatform(id, userId);
    }

    public void updatePlatformStatus(String id, Integer status) {
        domainService.updatePlatformStatus(id, status);
    }

    public void incrementViewCount(String id) {
        domainService.incrementViewCount(id);
    }

    public void incrementUseCount(String id) {
        domainService.incrementUseCount(id);
    }

    public Map<String, Object> getPlatformStat(String categoryId, String ownerDeptId) {
        return domainService.getPlatformStat(categoryId, ownerDeptId);
    }

    public String addPlatformDetail(Map<String, Object> data, String userId) {
        return domainService.addPlatformDetail(data, userId);
    }

    public void updatePlatformDetail(Map<String, Object> data, String userId) {
        domainService.updatePlatformDetail(data, userId);
    }

    public void deletePlatformDetail(String id) {
        domainService.deletePlatformDetail(id);
    }

    public void updateOnlineCount(String platformId, Integer count) {
        domainService.updateOnlineCount(platformId, count);
    }

    public void recordDowntime(String platformId) {
        domainService.recordDowntime(platformId);
    }
}
