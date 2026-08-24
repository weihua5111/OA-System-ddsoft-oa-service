package org.flowengine.admin.domain.model.market.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.market.entity.MarketAppClassifyEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppClassifyRepository;
import org.flowengine.admin.infrastructure.market.mapper.MarketAppClassifyMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 应用市场-应用分类仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class MarketAppClassifyRepositoryImpl implements MarketAppClassifyRepository {

    private final MarketAppClassifyMapper classifyMapper;

    @Override
    public MarketAppClassifyEntity findById(Long id) {
        return classifyMapper.selectById(id);
    }

    @Override
    public List<MarketAppClassifyEntity> findAllEnabled() {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppClassifyEntity::getStatus, MarketAppClassifyEntity.STATUS_ENABLED);
        wrapper.orderByAsc(MarketAppClassifyEntity::getSort);
        return classifyMapper.selectList(wrapper);
    }

    @Override
    public List<MarketAppClassifyEntity> findAll() {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(MarketAppClassifyEntity::getSort);
        return classifyMapper.selectList(wrapper);
    }

    @Override
    public List<MarketAppClassifyEntity> findByParentId(Long parentId) {
        return classifyMapper.selectByParentId(parentId);
    }

    @Override
    public MarketAppClassifyEntity findByCode(String code) {
        return classifyMapper.selectByCode(code);
    }

    @Override
    public Long save(MarketAppClassifyEntity entity) {
        classifyMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MarketAppClassifyEntity entity) {
        return classifyMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return classifyMapper.deleteById(id) > 0;
    }

    @Override
    public boolean hasChildren(Long parentId) {
        return classifyMapper.countByParentId(parentId) > 0;
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppClassifyEntity::getCode, code);
        if (excludeId != null) {
            wrapper.ne(MarketAppClassifyEntity::getId, excludeId);
        }
        return classifyMapper.selectCount(wrapper) > 0;
    }
}
