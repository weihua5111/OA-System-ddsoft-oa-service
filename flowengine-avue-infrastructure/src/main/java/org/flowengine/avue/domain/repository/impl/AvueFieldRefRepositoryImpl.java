package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.avue.domain.model.entity.AvueFieldRef;
import org.flowengine.avue.domain.repository.AvueFieldRefRepository;
import org.flowengine.infrastructure.avue.mapper.AvueFieldRefMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261003-chenweihua：列数据引用仓储实现
 */
@RequiredArgsConstructor
@Repository
public class AvueFieldRefRepositoryImpl implements AvueFieldRefRepository {

    private final AvueFieldRefMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<AvueFieldRef> selectByConfigId(String configId) {
        LambdaQueryWrapper<AvueFieldRef> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueFieldRef::getConfigId, configId)
                .eq(AvueFieldRef::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public AvueFieldRef selectByConfigAndField(String configId, String fieldProp) {
        LambdaQueryWrapper<AvueFieldRef> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(AvueFieldRef::getConfigId, configId)
                .eq(AvueFieldRef::getFieldProp, fieldProp)
                .eq(AvueFieldRef::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(AvueFieldRef entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(AvueFieldRef entity) {
        return mapper.updateById(entity);
    }

    @Override
    public int deleteByConfigId(String configId) {
        LambdaUpdateWrapper<AvueFieldRef> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AvueFieldRef::getConfigId, configId)
                .eq(AvueFieldRef::getDelFlag, NOT_DELETED)
                .set(AvueFieldRef::getDelFlag, DELETED)
                .set(AvueFieldRef::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
