package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvResourceTag;
import org.flowengine.reservation.domain.repository.FeRsvResourceTagRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvResourceTagMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 资源标签仓储实现。
 * 20261007-chenweihua：标签表无 del_flag，按主键/资源物理删除即可。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvResourceTagRepositoryImpl implements FeRsvResourceTagRepository {

    private final FeRsvResourceTagMapper mapper;

    @Override
    public List<FeRsvResourceTag> listByResourceId(Long resourceId) {
        LambdaQueryWrapper<FeRsvResourceTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceTag::getResourceId, resourceId)
                .orderByAsc(FeRsvResourceTag::getTagType)
                .orderByAsc(FeRsvResourceTag::getTagValue);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvResourceTag> listByPair(String tagType, String tagValue) {
        LambdaQueryWrapper<FeRsvResourceTag> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceTag::getTagType, tagType)
                .eq(FeRsvResourceTag::getTagValue, tagValue)
                .orderByAsc(FeRsvResourceTag::getResourceId);
        return mapper.selectList(wrapper);
    }

    @Override
    public int insert(FeRsvResourceTag tag) {
        return mapper.insert(tag);
    }

    @Override
    public int deleteByResourceId(Long resourceId) {
        LambdaUpdateWrapper<FeRsvResourceTag> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvResourceTag::getResourceId, resourceId);
        return mapper.delete(wrapper);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvResourceTag> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvResourceTag::getId, id);
        return mapper.delete(wrapper);
    }
}