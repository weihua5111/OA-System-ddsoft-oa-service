package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.MicroblogLikeEntity;
import org.flowengine.admin.domain.model.community.repository.MicroblogLikeRepository;
import org.flowengine.admin.infrastructure.community.mapper.MicroblogLikeMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 微博点赞仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class MicroblogLikeRepositoryAdapter implements MicroblogLikeRepository {

    private final MicroblogLikeMapper microblogLikeMapper;

    @Override
    public Optional<MicroblogLikeEntity> findById(Long id) {
        MicroblogLikeEntity entity = microblogLikeMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<MicroblogLikeEntity> findByMicroblogIdAndUserId(Long microblogId, Long userId) {
        LambdaQueryWrapper<MicroblogLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogLikeEntity::getMicroblogId, microblogId);
        wrapper.eq(MicroblogLikeEntity::getUserId, userId);
        MicroblogLikeEntity entity = microblogLikeMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<MicroblogLikeEntity> findByMicroblogId(Long microblogId) {
        LambdaQueryWrapper<MicroblogLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogLikeEntity::getMicroblogId, microblogId);
        wrapper.orderByDesc(MicroblogLikeEntity::getCreateTime);
        return microblogLikeMapper.selectList(wrapper);
    }

    @Override
    public Long countByMicroblogId(Long microblogId) {
        LambdaQueryWrapper<MicroblogLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogLikeEntity::getMicroblogId, microblogId);
        return microblogLikeMapper.selectCount(wrapper);
    }

    @Override
    public Long save(MicroblogLikeEntity entity) {
        microblogLikeMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MicroblogLikeEntity entity) {
        return microblogLikeMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return microblogLikeMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByMicroblogIdAndUserId(Long microblogId, Long userId) {
        LambdaQueryWrapper<MicroblogLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogLikeEntity::getMicroblogId, microblogId);
        wrapper.eq(MicroblogLikeEntity::getUserId, userId);
        return microblogLikeMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean existsByMicroblogIdAndUserId(Long microblogId, Long userId) {
        LambdaQueryWrapper<MicroblogLikeEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogLikeEntity::getMicroblogId, microblogId);
        wrapper.eq(MicroblogLikeEntity::getUserId, userId);
        return microblogLikeMapper.selectCount(wrapper) > 0;
    }
}
