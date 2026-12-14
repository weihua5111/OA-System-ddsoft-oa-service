package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.common.oa.OaConstants;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.flowengine.community.domain.service.oa.OaPlatformDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaPlatformDetailMapper;
import org.flowengine.community.infrastructure.oa.mapper.OaPlatformMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaPlatformDetailPO;
import org.flowengine.community.infrastructure.oa.persistence.OaPlatformPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 平台管理服务实现（Infrastructure Domain Service）
 *
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaPlatformDomainServiceImpl implements OaPlatformDomainService {

    private final OaPlatformMapper platformMapper;
    private final OaPlatformDetailMapper detailMapper;
    private final OaCacheService cacheService;

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findPlatformPage(String keyword, Integer status, String type, String level,
                                          String deployMode, String categoryId, String ownerDeptId,
                                          Integer isRecommend, Integer isHot, int pageNo, int pageSize) {
        String cacheKey = String.format("platform:list:%s:%s:%s:%s:%s:%s:%s:%s:%s:%d:%d",
                keyword, status, type, level, deployMode, categoryId, ownerDeptId, isRecommend, isHot, pageNo, pageSize);

        var cached = cacheService.getPlatformFromL1(cacheKey);
        if (cached != null) return OaPageResults.from((IPage<Object>) cached);

        var cachedL2 = cacheService.getFromL2Platform(cacheKey);
        if (cachedL2 != null) {
            cacheService.setPlatformToL1(cacheKey, cachedL2);
            return OaPageResults.from((IPage<Object>) cachedL2);
        }

        var page = platformMapper.selectPlatformPage(
                new Page<>(pageNo, pageSize), keyword, status, type, level, deployMode,
                categoryId, ownerDeptId, isRecommend, isHot);

        cacheService.setPlatformToL1(cacheKey, page);
        cacheService.setToL2Platform(cacheKey, page);
        log.info("PlatformPage query, total={}", page.getTotal());
        return OaPageResults.from(page);
    }

    @Override
    public Object findPlatformById(String id) {
        var cached = cacheService.getPlatformFromL1(id);
        if (cached != null) return cached;

        var cachedL2 = cacheService.getFromL2PlatformDetail(id);
        if (cachedL2 != null) {
            cacheService.setPlatformToL1(id, cachedL2);
            return cachedL2;
        }

        var platform = platformMapper.selectPlatformDetailById(id);
        if (platform != null) {
            cacheService.setPlatformToL1(id, platform);
            cacheService.setToL2PlatformDetail(id, platform);
        }
        return platform;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> findPlatformDetailWithContent(String id) {
        var platform = findPlatformById(id);
        if (platform == null) return null;

        List<OaPlatformDetailPO> details = detailMapper.selectByPlatformId(id);
        return Map.of(
                "platform", platform,
                "details", details
        );
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findPlatformDetails(String platformId) {
        return (List<Object>) (List<?>) detailMapper.selectByPlatformId(platformId);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findRecommendPlatforms(int limit) {
        String cacheKey = "recommend:" + limit;
        var cached = cacheService.getPlatformFromL1(cacheKey);
        if (cached != null) return (List<Object>) cached;

        var list = platformMapper.selectRecommendPlatforms(limit);
        cacheService.setPlatformToL1(cacheKey, list);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findHotPlatforms(int limit) {
        String cacheKey = "hot:" + limit;
        var cached = cacheService.getPlatformFromL1(cacheKey);
        if (cached != null) return (List<Object>) cached;

        var list = platformMapper.selectHotPlatforms(limit);
        cacheService.setPlatformToL1(cacheKey, list);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @Transactional
    public String createPlatform(Map<String, Object> data, String userId) {
        String lockKey = OaConstants.LOCK_PLATFORM_CREATE + userId;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaPlatformPO platform = new OaPlatformPO();
            platform.setPlatformNo(platformMapper.selectPlatformSerialNo());
            platform.setPlatformName((String) data.get("platformName"));
            platform.setType((String) data.get("type"));
            platform.setLevel((String) data.get("level"));
            platform.setDeployMode((String) data.get("deployMode"));
            platform.setCategoryId((String) data.get("categoryId"));
            platform.setOwnerDeptId((String) data.get("ownerDeptId"));
            platform.setCoverUrl((String) data.get("coverUrl"));
            platform.setContent((String) data.get("content"));
            platform.setCreateBy(userId);
            platform.setCreateTime(LocalDateTime.now());
            platform.setUpdateBy(userId);
            platform.setUpdateTime(LocalDateTime.now());
            platform.setDelFlag("0");
            platform.setStatus("1");

            platformMapper.insert(platform);
            cacheService.evictPlatformCache();

            log.info("Platform created id={}, no={}", platform.getId(), platform.getPlatformNo());
            return String.valueOf(platform.getId());

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updatePlatform(Map<String, Object> data, String userId) {
        String id = String.valueOf(data.get("id"));
        String lockKey = OaConstants.LOCK_PLATFORM_UPDATE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            OaPlatformPO platform = platformMapper.selectById(id);
            if (platform == null) throw new ServiceException("平台不存在");

            if (data.containsKey("platformName")) platform.setPlatformName((String) data.get("platformName"));
            if (data.containsKey("type")) platform.setType((String) data.get("type"));
            if (data.containsKey("level")) platform.setLevel((String) data.get("level"));
            if (data.containsKey("deployMode")) platform.setDeployMode((String) data.get("deployMode"));
            if (data.containsKey("status")) platform.setStatus((String) data.get("status"));

            platform.setUpdateBy(userId);
            platform.setUpdateTime(LocalDateTime.now());
            platformMapper.updateById(platform);

            cacheService.evictPlatformCache(id);
            cacheService.evictPlatformCache();

            log.info("Platform updated id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void deletePlatform(String id, String userId) {
        String lockKey = OaConstants.LOCK_PLATFORM_DELETE + id;
        if (!cacheService.tryLock(lockKey, 3, 30, TimeUnit.SECONDS)) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }

        try {
            platformMapper.deletePlatformByLogic(id);
            detailMapper.deleteByPlatformId(id);
            cacheService.evictPlatformCache(id);
            cacheService.evictPlatformCache();
            log.info("Platform deleted id={}", id);

        } finally {
            cacheService.unlock(lockKey);
        }
    }

    @Override
    @Transactional
    public void updatePlatformStatus(String id, Integer status) {
        platformMapper.updatePlatformStatus(id, status);
        cacheService.evictPlatformCache(id);
        cacheService.evictPlatformCache();
    }

    @Override
    public void incrementViewCount(String id) {
        platformMapper.incrementViewCount(id);
        cacheService.evictPlatformCache(id);
    }

    @Override
    public void incrementUseCount(String id) {
        platformMapper.incrementUseCount(id);
        cacheService.evictPlatformCache(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> getPlatformStat(String categoryId, String ownerDeptId) {
        String cacheKey = "stat:" + categoryId + ":" + ownerDeptId;
        var cached = cacheService.getPlatformFromL1(cacheKey);
        if (cached != null) return (Map<String, Object>) cached;

        Map<String, Object> stat = platformMapper.selectPlatformCountStat(categoryId, ownerDeptId);
        cacheService.setPlatformToL1(cacheKey, stat);
        return stat;
    }

    @Override
    @Transactional
    public String addPlatformDetail(Map<String, Object> data, String userId) {
        OaPlatformDetailPO detail = new OaPlatformDetailPO();
        detail.setPlatformId((String) data.get("platformId"));
        detail.setContent((String) data.get("content"));
        detail.setCreateBy(userId);
        detail.setCreateTime(LocalDateTime.now());
        detail.setUpdateBy(userId);
        detail.setUpdateTime(LocalDateTime.now());
        detail.setDelFlag("0");
        detail.setStatus("1");

        detailMapper.insert(detail);
        cacheService.evictPlatformCache(detail.getPlatformId());
        return String.valueOf(detail.getId());
    }

    @Override
    @Transactional
    public void updatePlatformDetail(Map<String, Object> data, String userId) {
        OaPlatformDetailPO detail = detailMapper.selectById((String) data.get("id"));
        if (detail == null) throw new ServiceException("详情不存在");

        if (data.containsKey("content")) detail.setContent((String) data.get("content"));
        if (data.containsKey("status")) detail.setStatus((String) data.get("status"));

        detail.setUpdateBy(userId);
        detail.setUpdateTime(LocalDateTime.now());
        detailMapper.updateById(detail);
        cacheService.evictPlatformCache(detail.getPlatformId());
    }

    @Override
    @Transactional
    public void deletePlatformDetail(String id) {
        OaPlatformDetailPO detail = detailMapper.selectById(id);
        if (detail != null) {
            detailMapper.deleteById(id);
            cacheService.evictPlatformCache(detail.getPlatformId());
        }
    }

    @Override
    public void updateOnlineCount(String platformId, Integer count) {
        platformMapper.updateOnlineCount(platformId, count);
        cacheService.evictPlatformCache(platformId);
    }

    @Override
    public void recordDowntime(String platformId) {
        platformMapper.recordDowntime(platformId);
        cacheService.evictPlatformCache(platformId);
    }
}
