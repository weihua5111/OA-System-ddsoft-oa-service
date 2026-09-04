package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.CollectedWorksLikeEntity;
import org.flowengine.admin.domain.model.community.repository.CollectedWorksLikeRepository;
import org.flowengine.admin.infrastructure.community.mapper.CollectedWorksLikeMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 作品集点赞仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class CollectedWorksLikeRepositoryAdapter implements CollectedWorksLikeRepository {

    private final CollectedWorksLikeMapper collectedWorksLikeMapper;

    @Override
    public Optional<CollectedWorksLikeEntity> findById(Long id) {
        CollectedWorksLikeEntity entity = collectedWorksLikeMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<CollectedWorksLikeEntity> findByWorksIdAndUserId(Long worksId, Long userId) {
        LambdaQueryWrapper<CollectedWorksLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksLikeEntity::getWorksId, worksId);
        wrapper.eq(CollectedWorksLikeEntity::getUserId, userId);
        CollectedWorksLikeEntity entity = collectedWorksLikeMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<CollectedWorksLikeEntity> findByWorksId(Long worksId) {
        LambdaQueryWrapper<CollectedWorksLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksLikeEntity::getWorksId, worksId);
        wrapper.orderByDesc(CollectedWorksLikeEntity::getCreateTime);
        return collectedWorksLikeMapper.selectList(wrapper);
    }

    @Override
    public Long countByWorksId(Long worksId) {
        LambdaQueryWrapper<CollectedWorksLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksLikeEntity::getWorksId, worksId);
        return collectedWorksLikeMapper.selectCount(wrapper);
    }

    @Override
    public Long save(CollectedWorksLikeEntity entity) {
        collectedWorksLikeMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(CollectedWorksLikeEntity entity) {
        return collectedWorksLikeMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return collectedWorksLikeMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByWorksIdAndUserId(Long worksId, Long userId) {
        LambdaQueryWrapper<CollectedWorksLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksLikeEntity::getWorksId, worksId);
        wrapper.eq(CollectedWorksLikeEntity::getUserId, userId);
        return collectedWorksLikeMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean existsByWorksIdAndUserId(Long worksId, Long userId) {
        LambdaQueryWrapper<CollectedWorksLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(CollectedWorksLikeEntity::getWorksId, worksId);
        wrapper.eq(CollectedWorksLikeEntity::getUserId, userId);
        return collectedWorksLikeMapper.selectCount(wrapper) > 0;
    }
}
