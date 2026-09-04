package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.PointsAccountEntity;
import org.flowengine.admin.domain.model.community.repository.PointsAccountRepository;
import org.flowengine.admin.infrastructure.community.mapper.PointsAccountMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 积分账户仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class PointsAccountRepositoryAdapter implements PointsAccountRepository {

    private final PointsAccountMapper pointsAccountMapper;

    @Override
    public Optional<PointsAccountEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<PointsAccountEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PointsAccountEntity::getUserId, userId);
        PointsAccountEntity entity = pointsAccountMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public PointsAccountEntity save(PointsAccountEntity entity) {
        pointsAccountMapper.insert(entity);
        return entity;
    }

    @Override
    public boolean updateById(PointsAccountEntity entity) {
        return pointsAccountMapper.updateById(entity) > 0;
    }

    @Override
    public int freezePoints(Long userId, Integer points, Integer version) {
        return pointsAccountMapper.freezePoints(userId, points, version);
    }

    @Override
    public int settleToAnswerer(Long answererId, Integer points, Integer version) {
        return pointsAccountMapper.settleToAnswerer(answererId, points, version);
    }

    @Override
    public int unfreezeAndDeduct(Long askerId, Integer points, Integer version) {
        return pointsAccountMapper.unfreezeAndDeduct(askerId, points, version);
    }

    @Override
    public void insertIfAbsent(Long id, Long userId, String userName, String tenantCode) {
        pointsAccountMapper.insertIfAbsent(id, userId, userName, tenantCode);
    }
}
