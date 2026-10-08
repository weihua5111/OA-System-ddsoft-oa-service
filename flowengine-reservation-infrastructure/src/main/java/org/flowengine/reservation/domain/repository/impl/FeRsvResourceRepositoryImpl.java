package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvResource;
import org.flowengine.reservation.domain.repository.FeRsvResourceRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvResourceMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 受约资源仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，与门户/服务仓储一致，
 * 避免 BaseMapper 的 updateById/deleteById 漏掉 del_flag 谓词而误删/误改已删除行。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvResourceRepositoryImpl implements FeRsvResourceRepository {

    private final FeRsvResourceMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public IPage<FeRsvResource> selectPage(IPage<FeRsvResource> page, Long serviceId, String type, String keyword) {
        LambdaQueryWrapper<FeRsvResource> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResource::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvResource::getServiceId, serviceId)
                .eq(StringUtils.isNotBlank(type), FeRsvResource::getResourceType, type)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvResource::getName, keyword)
                        .or().like(FeRsvResource::getCode, keyword))
                .orderByAsc(FeRsvResource::getSort)
                .orderByDesc(FeRsvResource::getCreateTime);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public FeRsvResource selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvResource> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResource::getId, id).eq(FeRsvResource::getDelFlag, NOT_DELETED).last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvResource> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvResource> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResource::getDelFlag, NOT_DELETED)
                .eq(FeRsvResource::getServiceId, serviceId)
                .orderByAsc(FeRsvResource::getSort)
                .orderByDesc(FeRsvResource::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvResource> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResource::getDelFlag, NOT_DELETED)
                .eq(FeRsvResource::getCode, code)
                .ne(excludeId != null, FeRsvResource::getId, excludeId)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }

    @Override
    public Long insert(FeRsvResource resource) {
        mapper.insert(resource);
        return resource.getId();
    }

    @Override
    public int update(FeRsvResource resource) {
        return mapper.updateById(resource);
    }

    @Override
    public int deleteById(Long id) {
        LambdaQueryWrapper<FeRsvResource> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResource::getId, id).eq(FeRsvResource::getDelFlag, NOT_DELETED);
        return mapper.delete(wrapper);
    }
}
