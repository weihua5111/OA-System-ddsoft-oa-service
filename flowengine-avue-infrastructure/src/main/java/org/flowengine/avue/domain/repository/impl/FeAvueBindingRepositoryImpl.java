package org.flowengine.avue.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.avue.domain.repository.FeAvueBindingRepository;
import org.flowengine.infrastructure.avue.mapper.FeAvueBindingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 20261003-chenweihua：绑定关系仓储实现
 * <p>
 * 与 AvueConfigRepositoryImpl 同一套约定：显式 del_flag 条件、显式逻辑删除，
 * 不依赖 MyBatis-Plus 的 @TableLogic 自动拦截。
 */
@RequiredArgsConstructor
@Repository
public class FeAvueBindingRepositoryImpl implements FeAvueBindingRepository {

    private final FeAvueBindingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeAvueBinding selectByConfigId(String configId) {
        LambdaQueryWrapper<FeAvueBinding> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeAvueBinding::getConfigId, configId)
                .eq(FeAvueBinding::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public FeAvueBinding selectByFormId(String formId) {
        LambdaQueryWrapper<FeAvueBinding> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeAvueBinding::getFormId, formId)
                .eq(FeAvueBinding::getDelFlag, NOT_DELETED)
                .orderByDesc(FeAvueBinding::getUpdateTime)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(FeAvueBinding entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(FeAvueBinding entity) {
        return mapper.updateById(entity);
    }

    @Override
    public int deleteByConfigId(String configId) {
        LambdaUpdateWrapper<FeAvueBinding> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeAvueBinding::getConfigId, configId)
                .eq(FeAvueBinding::getDelFlag, NOT_DELETED)
                .set(FeAvueBinding::getDelFlag, DELETED)
                .set(FeAvueBinding::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
