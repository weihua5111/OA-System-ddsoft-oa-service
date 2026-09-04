package org.flowengine.admin.infrastructure.community.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.community.entity.PointsRecordEntity;
import org.flowengine.admin.domain.model.community.repository.PointsRecordRepository;
import org.flowengine.admin.infrastructure.community.mapper.PointsRecordMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 积分流水仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class PointsRecordRepositoryAdapter implements PointsRecordRepository {

    private final PointsRecordMapper pointsRecordMapper;

    @Override
    public Optional<PointsRecordEntity> findById(Long id) {
        PointsRecordEntity entity = pointsRecordMapper.selectById(id);
        return Optional.ofNullable(entity);
    }

    @Override
    public List<PointsRecordEntity> findByUserId(Long userId) {
        LambdaQueryWrapper<PointsRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PointsRecordEntity::getUserId, userId);
        wrapper.orderByDesc(PointsRecordEntity::getCreateTime);
        return pointsRecordMapper.selectList(wrapper);
    }

    @Override
    public List<PointsRecordEntity> findByUserIdAndBizType(Long userId, String bizType) {
        LambdaQueryWrapper<PointsRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PointsRecordEntity::getUserId, userId);
        wrapper.eq(PointsRecordEntity::getBizType, bizType);
        wrapper.orderByDesc(PointsRecordEntity::getCreateTime);
        return pointsRecordMapper.selectList(wrapper);
    }

    @Override
    public Optional<PointsRecordEntity> findByUserIdAndRefId(Long userId, Long refId) {
        LambdaQueryWrapper<PointsRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PointsRecordEntity::getUserId, userId);
        wrapper.eq(PointsRecordEntity::getRefId, refId);
        PointsRecordEntity entity = pointsRecordMapper.selectOne(wrapper);
        return Optional.ofNullable(entity);
    }

    @Override
    public Long countByUserId(Long userId) {
        LambdaQueryWrapper<PointsRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PointsRecordEntity::getUserId, userId);
        return pointsRecordMapper.selectCount(wrapper);
    }

    @Override
    public Long save(PointsRecordEntity entity) {
        pointsRecordMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(PointsRecordEntity entity) {
        return pointsRecordMapper.updateById(entity) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return pointsRecordMapper.deleteById(id) > 0;
    }

    @Override
    public boolean saveBatch(List<PointsRecordEntity> entities) {
        for (PointsRecordEntity entity : entities) {
            pointsRecordMapper.insert(entity);
        }
        return true;
    }

    @Override
    public IPage<PointsRecordEntity> findPageByUserId(Integer pageNo, Integer pageSize, Long userId) {
        Page<PointsRecordEntity> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<PointsRecordEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PointsRecordEntity::getUserId, userId);
        wrapper.orderByDesc(PointsRecordEntity::getCreateTime);
        return pointsRecordMapper.selectPage(page, wrapper);
    }
}
