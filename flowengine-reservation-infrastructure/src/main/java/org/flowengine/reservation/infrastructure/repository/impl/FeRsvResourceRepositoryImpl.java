package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvResource;
import org.flowengine.reservation.domain.repository.FeRsvResourceRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvResourceMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourcePO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvResourceConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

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
    public PageResult<FeRsvResource> selectPage(int pageNum, int pageSize, Long serviceId, String type, String keyword) {
        LambdaQueryWrapper<FeRsvResourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourcePO::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvResourcePO::getServiceId, serviceId)
                .eq(StringUtils.isNotBlank(type), FeRsvResourcePO::getResourceType, type)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvResourcePO::getName, keyword)
                        .or().like(FeRsvResourcePO::getCode, keyword))
                .orderByAsc(FeRsvResourcePO::getSort)
                .orderByDesc(FeRsvResourcePO::getCreateTime);
        Page<FeRsvResourcePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvResourceConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FeRsvResource selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvResourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourcePO::getId, id).eq(FeRsvResourcePO::getDelFlag, NOT_DELETED).last("LIMIT 1");
        return FeRsvResourceConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvResource> listByServiceId(Long serviceId) {
        LambdaQueryWrapper<FeRsvResourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourcePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvResourcePO::getServiceId, serviceId)
                .orderByAsc(FeRsvResourcePO::getSort)
                .orderByDesc(FeRsvResourcePO::getCreateTime);
        return mapper.selectList(wrapper).stream().map(FeRsvResourceConverter::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        LambdaQueryWrapper<FeRsvResourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourcePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvResourcePO::getCode, code)
                .ne(excludeId != null, FeRsvResourcePO::getId, excludeId)
                .last("LIMIT 1");
        return mapper.selectCount(wrapper) > 0;
    }

    @Override
    public Long insert(FeRsvResource resource) {
        FeRsvResourcePO _po = FeRsvResourceConverter.toPO(resource);
        mapper.insert(_po);
        resource.setId(_po.getId());
        return resource.getId();
    }

    @Override
    public int update(FeRsvResource resource) {
        return mapper.updateById(FeRsvResourceConverter.toPO(resource));
    }

    @Override
    public int deleteById(Long id) {
        LambdaQueryWrapper<FeRsvResourcePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourcePO::getId, id).eq(FeRsvResourcePO::getDelFlag, NOT_DELETED);
        return mapper.delete(wrapper);
    }
}
