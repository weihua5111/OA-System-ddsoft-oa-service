package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaServiceDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaServiceDetailMapper;
import org.flowengine.community.infrastructure.oa.mapper.OaServiceMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceDetailPO;
import org.flowengine.community.infrastructure.oa.persistence.OaServicePO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 服务管理服务实现（Infrastructure Domain Service）
 *
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaServiceDomainServiceImpl implements OaServiceDomainService {

    private final OaServiceMapper serviceMapper;
    private final OaServiceDetailMapper detailMapper;
    private final OaCacheService cacheService;

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findServicePage(String keyword, Integer status, String type, String level,
                                         String categoryId, Integer isRecommend, Integer isHot,
                                         Integer isNew, Integer isFree, int pageNo, int pageSize) {
        String cacheKey = String.format("service:list:%s:%s:%s:%s:%s:%s:%s:%s:%s:%d:%d",
                keyword, status, type, level, categoryId, isRecommend, isHot, isNew, isFree, pageNo, pageSize);

        var cached = cacheService.getServiceFromL1(cacheKey);
        if (cached != null) return OaPageResults.from((IPage<Object>) cached);

        var cachedL2 = cacheService.getFromL2Service(cacheKey);
        if (cachedL2 != null) {
            cacheService.setServiceToL1(cacheKey, cachedL2);
            return OaPageResults.from((IPage<Object>) cachedL2);
        }

        var page = serviceMapper.selectServicePage(
                new Page<>(pageNo, pageSize), keyword, status, type, level, categoryId,
                isRecommend, isHot, isNew, isFree);

        cacheService.setServiceToL1(cacheKey, page);
        cacheService.setToL2Service(cacheKey, page);
        log.info("ServicePage query, total={}", page.getTotal());
        return OaPageResults.from(page);
    }

    @Override
    public Object findServiceById(String id) {
        var cached = cacheService.getServiceFromL1(id);
        if (cached != null) return cached;

        var cachedL2 = cacheService.getFromL2ServiceDetail(id);
        if (cachedL2 != null) {
            cacheService.setServiceToL1(id, cachedL2);
            return cachedL2;
        }

        var service = serviceMapper.selectServiceDetailById(id);
        if (service != null) {
            cacheService.setServiceToL1(id, service);
            cacheService.setToL2ServiceDetail(id, service);
        }
        return service;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> findServiceDetailWithContent(String id) {
        var service = findServiceById(id);
        if (service == null) return null;

        List<OaServiceDetailPO> details = detailMapper.selectByServiceId(id);
        return Map.of(
                "service", service,
                "details", details
        );
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findServiceDetails(String serviceId) {
        return (List<Object>) (List<?>) detailMapper.selectByServiceId(serviceId);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findRecommendServices(int limit) {
        String cacheKey = "recommend:" + limit;
        var cached = cacheService.getServiceFromL1(cacheKey);
        if (cached != null) return (List<Object>) cached;

        var list = serviceMapper.selectRecommendServices(limit);
        cacheService.setServiceToL1(cacheKey, list);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findHotServices(int limit) {
        String cacheKey = "hot:" + limit;
        var cached = cacheService.getServiceFromL1(cacheKey);
        if (cached != null) return (List<Object>) cached;

        var list = serviceMapper.selectHotServices(limit);
        cacheService.setServiceToL1(cacheKey, list);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findNewServices(int limit) {
        String cacheKey = "new:" + limit;
        var cached = cacheService.getServiceFromL1(cacheKey);
        if (cached != null) return (List<Object>) cached;

        var list = serviceMapper.selectNewServices(limit);
        cacheService.setServiceToL1(cacheKey, list);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @Transactional
    public String createService(Map<String, Object> data, String userId) {
        String lockKey = OaConstants.LOCK_SERVICE_CREATE + userId;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaServicePO service = new OaServicePO();
            service.setServiceNo(serviceMapper.selectServiceSerialNo());
            service.setServiceName((String) data.get("serviceName"));
            service.setType((String) data.get("type"));
            service.setLevel((String) data.get("level"));
            service.setCategoryId((String) data.get("categoryId"));
            service.setCoverUrl((String) data.get("coverUrl"));
            service.setContent((String) data.get("content"));
            service.setCreateBy(userId);
            service.setCreateTime(LocalDateTime.now());
            service.setUpdateBy(userId);
            service.setUpdateTime(LocalDateTime.now());
            service.setDelFlag("0");
            service.setStatus("1");
            service.setViewCount(0);
            service.setUseCount(0);
            service.setFavoriteCount(0);

            serviceMapper.insert(service);
            cacheService.evictServiceCache();
            log.info("Service created id={}, no={}", service.getId(), service.getServiceNo());
            return String.valueOf(service.getId());

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updateService(Map<String, Object> data, String userId) {
        String id = String.valueOf(data.get("id"));
        String lockKey = OaConstants.LOCK_SERVICE_UPDATE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaServicePO service = serviceMapper.selectById(id);
            if (service == null) throw new ServiceException("服务不存在");

            if (data.containsKey("serviceName")) service.setServiceName((String) data.get("serviceName"));
            if (data.containsKey("type")) service.setType((String) data.get("type"));
            if (data.containsKey("level")) service.setLevel((String) data.get("level"));
            if (data.containsKey("status")) service.setStatus((String) data.get("status"));

            service.setUpdateBy(userId);
            service.setUpdateTime(LocalDateTime.now());
            serviceMapper.updateById(service);
            cacheService.evictServiceCache(id);
            cacheService.evictServiceCache();
            log.info("Service updated id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void deleteService(String id, String userId) {
        String lockKey = OaConstants.LOCK_SERVICE_DELETE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            serviceMapper.deleteServiceByLogic(id);
            detailMapper.deleteByServiceId(id);
            cacheService.evictServiceCache(id);
            cacheService.evictServiceCache();
            log.info("Service deleted id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updateServiceStatus(String id, Integer status) {
        serviceMapper.updateServiceStatus(id, status);
        cacheService.evictServiceCache(id);
        cacheService.evictServiceCache();
    }

    @Override
    public void incrementViewCount(String id) {
        serviceMapper.incrementViewCount(id);
        cacheService.evictServiceCache(id);
    }

    @Override
    public void incrementUseCount(String id) {
        serviceMapper.incrementUseCount(id);
        cacheService.evictServiceCache(id);
    }

    @Override
    public void favoriteService(String id) {
        serviceMapper.incrementFavoriteCount(id);
        cacheService.evictServiceCache(id);
    }

    @Override
    public void unfavoriteService(String id) {
        serviceMapper.decrementFavoriteCount(id);
        cacheService.evictServiceCache(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> getServiceStat(String categoryId) {
        String cacheKey = "stat:" + categoryId;
        var cached = cacheService.getServiceFromL1(cacheKey);
        if (cached != null) return (Map<String, Object>) cached;

        Map<String, Object> stat = serviceMapper.selectServiceCountStat(categoryId);
        cacheService.setServiceToL1(cacheKey, stat);
        return stat;
    }

    @Override
    @Transactional
    public String addServiceDetail(Map<String, Object> data, String userId) {
        OaServiceDetailPO detail = new OaServiceDetailPO();
        detail.setServiceId((String) data.get("serviceId"));
        detail.setContent((String) data.get("content"));
        detail.setCreateBy(userId);
        detail.setCreateTime(LocalDateTime.now());
        detail.setUpdateBy(userId);
        detail.setUpdateTime(LocalDateTime.now());
        detail.setDelFlag("0");
        detail.setStatus("1");

        detailMapper.insert(detail);
        cacheService.evictServiceCache(detail.getServiceId());
        return String.valueOf(detail.getId());
    }

    @Override
    @Transactional
    public void updateServiceDetail(Map<String, Object> data, String userId) {
        OaServiceDetailPO detail = detailMapper.selectById((String) data.get("id"));
        if (detail == null) throw new ServiceException("详情不存在");

        if (data.containsKey("content")) detail.setContent((String) data.get("content"));
        if (data.containsKey("status")) detail.setStatus((String) data.get("status"));

        detail.setUpdateBy(userId);
        detail.setUpdateTime(LocalDateTime.now());
        detailMapper.updateById(detail);
        cacheService.evictServiceCache(detail.getServiceId());
    }

    @Override
    @Transactional
    public void deleteServiceDetail(String id) {
        OaServiceDetailPO detail = detailMapper.selectById(id);
        if (detail != null) {
            detailMapper.deleteById(id);
            cacheService.evictServiceCache(detail.getServiceId());
        }
    }
}
