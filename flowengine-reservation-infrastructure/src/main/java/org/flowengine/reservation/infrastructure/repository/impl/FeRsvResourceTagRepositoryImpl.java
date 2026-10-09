package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvResourceTag;
import org.flowengine.reservation.domain.repository.FeRsvResourceTagRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvResourceTagMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvResourceTagConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourceTagPO;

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
        LambdaQueryWrapper<FeRsvResourceTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceTagPO::getResourceId, resourceId)
                .orderByAsc(FeRsvResourceTagPO::getTagType)
                .orderByAsc(FeRsvResourceTagPO::getTagValue);
        return mapper.selectList(wrapper).stream().map(FeRsvResourceTagConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvResourceTag> listByPair(String tagType, String tagValue) {
        LambdaQueryWrapper<FeRsvResourceTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceTagPO::getTagType, tagType)
                .eq(FeRsvResourceTagPO::getTagValue, tagValue)
                .orderByAsc(FeRsvResourceTagPO::getResourceId);
        return mapper.selectList(wrapper).stream().map(FeRsvResourceTagConverter::toDomain).toList();
    }

    @Override
    public int insert(FeRsvResourceTag tag) {
        return mapper.insert(FeRsvResourceTagConverter.toPO(tag));
    }

    @Override
    public int deleteByResourceId(Long resourceId) {
        LambdaUpdateWrapper<FeRsvResourceTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvResourceTagPO::getResourceId, resourceId);
        return mapper.delete(wrapper);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvResourceTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvResourceTagPO::getId, id);
        return mapper.delete(wrapper);
    }
}
