package org.flowengine.admin.infrastructure.market.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.market.entity.MarketAppClassifyEntity;
import org.flowengine.admin.domain.model.market.repository.MarketAppClassifyRepository;
import org.flowengine.admin.infrastructure.market.mapper.MarketAppClassifyMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 应用市场-应用分类仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class MarketAppClassifyRepositoryAdapter implements MarketAppClassifyRepository {

    private final MarketAppClassifyMapper marketAppClassifyMapper;

    @Override
    public Optional<MarketAppClassifyEntity> findById(Long id) {
        MarketAppClassifyEntity entity = marketAppClassifyMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<MarketAppClassifyEntity> findAllEnabled() {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppClassifyEntity::getStatus, MarketAppClassifyEntity.STATUS_ENABLED);
        wrapper.orderByAsc(MarketAppClassifyEntity::getSort);
        return marketAppClassifyMapper.selectList(wrapper);
    }

    @Override
    public List<MarketAppClassifyEntity> findAll() {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(MarketAppClassifyEntity::getSort);
        return marketAppClassifyMapper.selectList(wrapper);
    }

    @Override
    public List<MarketAppClassifyEntity> findByParentId(Long parentId) {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppClassifyEntity::getParentId, parentId);
        wrapper.orderByAsc(MarketAppClassifyEntity::getSort);
        return marketAppClassifyMapper.selectList(wrapper);
    }

    @Override
    public MarketAppClassifyEntity findByCode(String code) {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppClassifyEntity::getCode, code);
        return marketAppClassifyMapper.selectOne(wrapper);
    }

    @Override
    public Long save(MarketAppClassifyEntity entity) {
        marketAppClassifyMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MarketAppClassifyEntity entity) {
        return marketAppClassifyMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return marketAppClassifyMapper.deleteById(id) > 0;
    }

    @Override
    public boolean hasChildren(Long parentId) {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppClassifyEntity::getParentId, parentId);
        return marketAppClassifyMapper.selectCount(wrapper) > 0;
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        LambdaQueryWrapper<MarketAppClassifyEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppClassifyEntity::getCode, code);
        if (excludeId != null) {
            wrapper.ne(MarketAppClassifyEntity::getId, excludeId);
        }
        return marketAppClassifyMapper.selectCount(wrapper) > 0;
    }
}
