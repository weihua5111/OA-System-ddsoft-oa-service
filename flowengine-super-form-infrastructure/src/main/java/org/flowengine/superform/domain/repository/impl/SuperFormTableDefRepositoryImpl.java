package org.flowengine.superform.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.superform.mapper.SuperFormTableDefMapper;
import org.flowengine.superform.domain.model.entity.SuperFormTableDef;
import org.flowengine.superform.domain.repository.SuperFormTableDefRepository;
import org.springframework.stereotype.Repository;

/**
 * 超级表格定义仓储实现（DDD Infrastructure 层）
 * <p>
 * 20261108-chenweihua：新增超级表格定义仓储实现。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class SuperFormTableDefRepositoryImpl implements SuperFormTableDefRepository {

    private final SuperFormTableDefMapper superFormTableDefMapper;

    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public SuperFormTableDef selectByConfigId(Long configId) {
        LambdaQueryWrapper<SuperFormTableDef> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SuperFormTableDef::getConfigId, configId)
               .eq(SuperFormTableDef::getDelFlag, NOT_DELETED);
        return superFormTableDefMapper.selectOne(wrapper);
    }

    @Override
    public int insert(SuperFormTableDef entity) {
        return superFormTableDefMapper.insert(entity);
    }

    @Override
    public int updateById(SuperFormTableDef entity) {
        return superFormTableDefMapper.updateById(entity);
    }
}
