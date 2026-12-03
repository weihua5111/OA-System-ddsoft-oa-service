package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.community.aggregate.PointsAccount;
import org.flowengine.community.domain.model.community.aggregate.PointsRecord;
import org.flowengine.community.domain.repository.community.PointsRepository;
import org.flowengine.community.infrastructure.community.mapper.PointsAccountMapper;
import org.flowengine.community.infrastructure.community.mapper.PointsRecordMapper;
import org.flowengine.community.infrastructure.community.persistence.PointsAccountPO;
import org.flowengine.community.infrastructure.community.persistence.PointsRecordPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** PointsRepository 的 infrastructure 适配器。 */
@Repository
@RequiredArgsConstructor
public class PointsRepositoryImpl implements PointsRepository {

    private final PointsAccountMapper pointsAccountMapper;
    private final PointsRecordMapper pointsRecordMapper;

    @Override
    public PointsAccount findAccountByUserId(Long userId) {
        return BeanUtil.copyProperties(
                pointsAccountMapper.selectOne(
                        new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, userId)),
                PointsAccount.class);
    }

    @Override
    public long countAccountByUserId(Long userId) {
        Long count = pointsAccountMapper.selectCount(
                new LambdaQueryWrapper<PointsAccountPO>().eq(PointsAccountPO::getUserId, userId));
        return count == null ? 0L : count;
    }

    @Override
    public void insertAccount(PointsAccount account) {
        pointsAccountMapper.insert(BeanUtil.copyProperties(account, PointsAccountPO.class));
    }

    @Override
    public int freezePoints(Long userId, int amount) {
        return pointsAccountMapper.freezePoints(userId, amount);
    }

    @Override
    public int settleFrozen(Long userId, int amount) {
        return pointsAccountMapper.settleFrozen(userId, amount);
    }

    @Override
    public int debitFromFrozen(Long userId, int amount) {
        return pointsAccountMapper.debitFromFrozen(userId, amount);
    }

    @Override
    public int creditToTotal(Long userId, int amount) {
        return pointsAccountMapper.creditToTotal(userId, amount);
    }

    @Override
    public int debitAvailable(Long userId, int amount) {
        return pointsAccountMapper.debitAvailable(userId, amount);
    }

    @Override
    public void insertRecord(PointsRecord record) {
        pointsRecordMapper.insert(BeanUtil.copyProperties(record, PointsRecordPO.class));
    }

    @Override
    public List<Map<String, Object>> selectRecordsByUserId(Long userId, int offset, int limit) {
        return pointsRecordMapper.selectByUserId(userId, offset, limit);
    }

    @Override
    public int countRecordsByUserId(Long userId) {
        return pointsRecordMapper.countByUserId(userId);
    }
}
