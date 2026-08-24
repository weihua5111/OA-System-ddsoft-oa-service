package org.flowengine.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.service.domain.bo.ServicePlatformBo;
import org.flowengine.service.domain.entity.ServicePlatform;
import org.flowengine.service.infrastructure.mapper.ServicePlatformMapper;
import org.flowengine.service.service.IServicePlatformService;
import org.springframework.stereotype.Service;

/**
 * 服务平台Service实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServicePlatformServiceImpl implements IServicePlatformService {

    private final ServicePlatformMapper platformMapper;

    @Override
    public IPage<ServicePlatform> queryPageList(ServicePlatformBo bo) {
        Page<ServicePlatform> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        LambdaQueryWrapper<ServicePlatform> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(bo.getName() != null, ServicePlatform::getName, bo.getName())
               .eq(bo.getStatus() != null, ServicePlatform::getStatus, bo.getStatus())
               .orderByDesc(ServicePlatform::getCreateTime);
        return platformMapper.selectPage(page, wrapper);
    }

    @Override
    public ServicePlatform queryById(Long id) {
        return platformMapper.selectById(id);
    }

    @Override
    public Long insertByBo(ServicePlatformBo bo) {
        ServicePlatform platform = new ServicePlatform();
        platform.setName(bo.getName());
        platform.setLogo(bo.getLogo());
        platform.setDescription(bo.getDescription());
        platform.setCoverImage(bo.getCoverImage());
        platform.setBackgroundImage(bo.getBackgroundImage());
        platform.setPlatformType(bo.getPlatformType());
        platform.setUrl(bo.getUrl());
        platform.setContactName(bo.getContactName());
        platform.setContactPhone(bo.getContactPhone());
        platform.setContactEmail(bo.getContactEmail());
        platform.setCategoryId(bo.getCategoryId());
        platform.setTags(bo.getTags());
        platform.setStatus(bo.getStatus() != null ? bo.getStatus() : ServicePlatform.STATUS_DRAFT);
        platform.setSort(bo.getSort());
        platform.setViews(0L);
        platform.setApplyCount(0L);
        platform.setDelFlag("0");
        platformMapper.insert(platform);
        return platform.getId();
    }

    @Override
    public Boolean updateByBo(ServicePlatformBo bo) {
        ServicePlatform existing = platformMapper.selectById(bo.getId());
        if (existing == null) {
            return false;
        }
        if (bo.getName() != null) existing.setName(bo.getName());
        if (bo.getLogo() != null) existing.setLogo(bo.getLogo());
        if (bo.getDescription() != null) existing.setDescription(bo.getDescription());
        if (bo.getCoverImage() != null) existing.setCoverImage(bo.getCoverImage());
        if (bo.getBackgroundImage() != null) existing.setBackgroundImage(bo.getBackgroundImage());
        if (bo.getPlatformType() != null) existing.setPlatformType(bo.getPlatformType());
        if (bo.getUrl() != null) existing.setUrl(bo.getUrl());
        if (bo.getContactName() != null) existing.setContactName(bo.getContactName());
        if (bo.getContactPhone() != null) existing.setContactPhone(bo.getContactPhone());
        if (bo.getContactEmail() != null) existing.setContactEmail(bo.getContactEmail());
        if (bo.getCategoryId() != null) existing.setCategoryId(bo.getCategoryId());
        if (bo.getTags() != null) existing.setTags(bo.getTags());
        if (bo.getStatus() != null) existing.setStatus(bo.getStatus());
        if (bo.getSort() != null) existing.setSort(bo.getSort());
        return platformMapper.updateById(existing) > 0;
    }

    @Override
    public Boolean deleteById(Long id) {
        return platformMapper.deleteById(id) > 0;
    }

    @Override
    public Boolean publish(Long id) {
        ServicePlatform platform = platformMapper.selectById(id);
        if (platform == null) {
            return false;
        }
        platform.setStatus(ServicePlatform.STATUS_PUBLISHED);
        return platformMapper.updateById(platform) > 0;
    }

    @Override
    public java.util.Map<String, Object> getStatistics(Long id) {
        ServicePlatform platform = platformMapper.selectById(id);
        if (platform == null) {
            return java.util.Collections.emptyMap();
        }
        java.util.Map<String, Object> stats = new java.util.HashMap<>();
        stats.put("views", platform.getViews());
        stats.put("applyCount", platform.getApplyCount());
        stats.put("status", platform.getStatus());
        return stats;
    }

    @Override
    public void incrementViews(Long id) {
        ServicePlatform platform = platformMapper.selectById(id);
        if (platform != null) {
            platform.setViews(platform.getViews() + 1);
            platformMapper.updateById(platform);
        }
    }

    @Override
    public Boolean deleteByIds(java.util.List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        return platformMapper.deleteBatchIds(ids) > 0;
    }
}
