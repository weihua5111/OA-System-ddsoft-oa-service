package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.MicroblogForwardEntity;
import org.flowengine.admin.domain.model.community.repository.MicroblogForwardRepository;
import org.flowengine.admin.infrastructure.community.mapper.MicroblogForwardMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 微博转发仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class MicroblogForwardRepositoryAdapter implements MicroblogForwardRepository {

    private final MicroblogForwardMapper microblogForwardMapper;

    @Override
    public Optional<MicroblogForwardEntity> findById(Long id) {
        MicroblogForwardEntity entity = microblogForwardMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<MicroblogForwardEntity> findByOriginalId(Long originalId) {
        LambdaQueryWrapper<MicroblogForwardEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogForwardEntity::getOriginalId, originalId);
        wrapper.orderByDesc(MicroblogForwardEntity::getCreateTime);
        return microblogForwardMapper.selectList(wrapper);
    }

    @Override
    public Optional<MicroblogForwardEntity> findByForwardId(Long forwardId) {
        LambdaQueryWrapper<MicroblogForwardEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogForwardEntity::getForwardId, forwardId);
        MicroblogForwardEntity entity = microblogForwardMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<MicroblogForwardEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<MicroblogForwardEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogForwardEntity::getUserId, userId);
        wrapper.orderByDesc(MicroblogForwardEntity::getCreateTime);
        return microblogForwardMapper.selectList(wrapper);
    }

    @Override
    public Long countByOriginalId(Long originalId) {
        LambdaQueryWrapper<MicroblogForwardEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogForwardEntity::getOriginalId, originalId);
        return microblogForwardMapper.selectCount(wrapper);
    }

    @Override
    public Long save(MicroblogForwardEntity entity) {
        microblogForwardMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(MicroblogForwardEntity entity) {
        return microblogForwardMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return microblogForwardMapper.deleteById(id) > 0;
    }

    @Override
    public boolean deleteByOriginalId(Long originalId) {
        LambdaQueryWrapper<MicroblogForwardEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogForwardEntity::getOriginalId, originalId);
        return microblogForwardMapper.delete(wrapper) > 0;
    }

    @Override
    public boolean existsByOriginalIdAndUserId(Long originalId, Long userId) {
        LambdaQueryWrapper<MicroblogForwardEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MicroblogForwardEntity::getOriginalId, originalId);
        wrapper.eq(MicroblogForwardEntity::getUserId, userId);
        return microblogForwardMapper.selectCount(wrapper) > 0;
    }
}
