package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksCollectEntity;
import org.flowengine.admin.domain.model.community.repository.CollectedWorksCollectRepository;
import org.flowengine.admin.infrastructure.community.mapper.CollectedWorksCollectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 作品集收藏仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class CollectedWorksCollectRepositoryAdapter implements CollectedWorksCollectRepository {

    private final CollectedWorksCollectMapper collectedWorksCollectMapper;

    @Override
    public Optional<CollectedWorksCollectEntity> findById(Long id) {
        CollectedWorksCollectEntity entity = collectedWorksCollectMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<CollectedWorksCollectEntity> findByWorksIdAndUserId(Long worksId, Long userId) {
        LambdaQueryWrapper<CollectedWorksCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksCollectEntity::getWorksId, worksId);
        wrapper.eq(CollectedWorksCollectEntity::getUserId, userId);
        CollectedWorksCollectEntity entity = collectedWorksCollectMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<CollectedWorksCollectEntity> findByWorksId(Long worksId) {
        LambdaQueryWrapper<CollectedWorksCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksCollectEntity::getWorksId, worksId);
        wrapper.orderByDesc(CollectedWorksCollectEntity::getCreateTime);
        return collectedWorksCollectMapper.selectList(wrapper);
    }

    @Override
    public List<CollectedWorksCollectEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<CollectedWorksCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksCollectEntity::getUserId, userId);
        wrapper.orderByDesc(CollectedWorksCollectEntity::getCreateTime);
        return collectedWorksCollectMapper.selectList(wrapper);
    }

    @Override
    public Long countByWorksId(Long worksId) {
        LambdaQueryWrapper<CollectedWorksCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksCollectEntity::getWorksId, worksId);
        return collectedWorksCollectMapper.selectCount(wrapper);
    }

    @Override
    public Long save(CollectedWorksCollectEntity entity) {
        collectedWorksCollectMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(CollectedWorksCollectEntity entity) {
        return collectedWorksCollectMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return collectedWorksCollectMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByWorksIdAndUserId(Long worksId, Long userId) {
        LambdaQueryWrapper<CollectedWorksCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksCollectEntity::getWorksId, worksId);
        wrapper.eq(CollectedWorksCollectEntity::getUserId, userId);
        return collectedWorksCollectMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean existsByWorksIdAndUserId(Long worksId, Long userId) {
        LambdaQueryWrapper<CollectedWorksCollectEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksCollectEntity::getWorksId, worksId);
        wrapper.eq(CollectedWorksCollectEntity::getUserId, userId);
        return collectedWorksCollectMapper.selectCount(wrapper) > 0;
    }
}
