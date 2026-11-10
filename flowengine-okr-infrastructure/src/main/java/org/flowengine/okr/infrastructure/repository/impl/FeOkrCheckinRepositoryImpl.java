package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.enums.CheckinGranularityEnum;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrCheckinMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrCheckinPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrCheckinConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 打卡仓储实现。
 * 20261010-chenweihua：selectByKrAndWeek 是「同一 KR 同一周只允许一条打卡」的应用层判据入口，
 * 库上另有唯一索引兜底并发写入。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrCheckinRepositoryImpl implements FeOkrCheckinRepository {

    private final FeOkrCheckinMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrCheckin selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrCheckinPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCheckinPO::getId, id)
                .eq(FeOkrCheckinPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrCheckinConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrCheckin> selectByKeyResultId(Long keyResultId) {
        if (keyResultId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrCheckinPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCheckinPO::getKeyResultId, keyResultId)
                .eq(FeOkrCheckinPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrCheckinPO::getCycleWeek)
                .orderByAsc(FeOkrCheckinPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrCheckinConverter::toDomain).toList();
    }

    /**
     * 周卡查重判据。20261110-chenweihua：条件里钉死 granularity='week'——
     * 日打卡同表存放，不加这一条，某天的日卡就会把那一周的周卡名额占掉，
     * 用户再也提交不了本周打卡（库上部分唯一索引同理，这里与它保持同一口径）。
     */
    @Override
    public FeOkrCheckin selectByKrAndWeek(Long keyResultId, Integer cycleWeek) {
        if (keyResultId == null || cycleWeek == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrCheckinPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCheckinPO::getKeyResultId, keyResultId)
                .eq(FeOkrCheckinPO::getCycleWeek, cycleWeek)
                .eq(FeOkrCheckinPO::getGranularity, CheckinGranularityEnum.WEEK.getCode())
                .eq(FeOkrCheckinPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrCheckinConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrCheckin> selectByKeyResultIds(Collection<Long> keyResultIds) {
        if (keyResultIds == null || keyResultIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrCheckinPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrCheckinPO::getKeyResultId, keyResultIds)
                .eq(FeOkrCheckinPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrCheckinPO::getKeyResultId)
                .orderByAsc(FeOkrCheckinPO::getCycleWeek);
        return mapper.selectList(wrapper).stream().map(FeOkrCheckinConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrCheckin> selectByCycleAndWeek(Long cycleId, Integer cycleWeek) {
        if (cycleId == null || cycleWeek == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrCheckinPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCheckinPO::getCycleId, cycleId)
                .eq(FeOkrCheckinPO::getCycleWeek, cycleWeek)
                .eq(FeOkrCheckinPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrCheckinConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeOkrCheckin> selectPage(int pageNum, int pageSize, Long cycleId, Long keyResultId,
                                               Long ownerId, Collection<Long> visibleKeyResultIds) {
        // 20261110-chenweihua（审计 B4）：visibleKeyResultIds 是应用层算好的「可见 KR 集合」，
        // 在这里下推成 IN，分页与 total 全部交给数据库。
        // 三个入参语义必须分清：null = 不加这层限制；空集合 = 一个 KR 都不可见 ⇒ 空页。
        // 空集合绝不能图省事直接丢给 MP：`IN ()` 在 PG 是语法错误，而"顺手当成不过滤"
        // 就是越权放出全公司打卡，所以这里显式短路。
        if (visibleKeyResultIds != null && visibleKeyResultIds.isEmpty()) {
            return PageResult.of(List.of(), 0L, pageNum, pageSize);
        }
        LambdaQueryWrapper<FeOkrCheckinPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrCheckinPO::getDelFlag, NOT_DELETED)
                .eq(cycleId != null, FeOkrCheckinPO::getCycleId, cycleId)
                .eq(keyResultId != null, FeOkrCheckinPO::getKeyResultId, keyResultId)
                .eq(ownerId != null, FeOkrCheckinPO::getOwnerId, ownerId)
                .in(visibleKeyResultIds != null, FeOkrCheckinPO::getKeyResultId, visibleKeyResultIds)
                .orderByDesc(FeOkrCheckinPO::getCycleWeek)
                .orderByDesc(FeOkrCheckinPO::getId);
        Page<FeOkrCheckinPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrCheckinConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeOkrCheckin checkin) {
        FeOkrCheckinPO po = FeOkrCheckinConverter.toPO(checkin);
        mapper.insert(po);
        checkin.setId(po.getId());
        return checkin.getId();
    }

    @Override
    public int update(FeOkrCheckin checkin) {
        return mapper.updateById(FeOkrCheckinConverter.toPO(checkin));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrCheckinPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrCheckinPO::getId, id)
                .eq(FeOkrCheckinPO::getDelFlag, NOT_DELETED)
                .set(FeOkrCheckinPO::getDelFlag, DELETED)
                .set(FeOkrCheckinPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
