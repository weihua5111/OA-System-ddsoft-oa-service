package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCapacityMapper;
import org.flowengine.infrastructure.pm.persistence.PmCapacityPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmCapacityConverter;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.flowengine.pm.domain.repository.PmCapacityRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_capacity 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCapacityRepositoryImpl implements PmCapacityRepository {

    private final PmCapacityMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmCapacity selectById(Long id) {
        LambdaQueryWrapper<PmCapacityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCapacityPO::getId, id);
        wrapper.eq(PmCapacityPO::getDelFlag, NOT_DELETED);
        return PmCapacityConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmCapacity> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCapacityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCapacityPO::getId, ids);
        wrapper.eq(PmCapacityPO::getDelFlag, NOT_DELETED);
        return PmCapacityConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCapacity> selectByUserId(Long userId) {
        LambdaQueryWrapper<PmCapacityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCapacityPO::getUserId, userId);
        wrapper.eq(PmCapacityPO::getDelFlag, NOT_DELETED);
        return PmCapacityConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCapacity> selectByUserIds(Collection<Long> userIds) {
        LambdaQueryWrapper<PmCapacityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCapacityPO::getUserId, userIds);
        wrapper.eq(PmCapacityPO::getDelFlag, NOT_DELETED);
        return PmCapacityConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCapacity> selectAll() {
        LambdaQueryWrapper<PmCapacityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCapacityPO::getDelFlag, NOT_DELETED);
        return PmCapacityConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmCapacity entity) {
        PmCapacityPO po = PmCapacityConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmCapacity patch) {
        LambdaUpdateWrapper<PmCapacityPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmCapacityPO::getId, patch.getId());
        wrapper.eq(PmCapacityPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmCapacityPO::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmCapacityPO::getUserName, patch.getUserName())
               .set(patch.getWeeklyHours() != null, PmCapacityPO::getWeeklyHours, patch.getWeeklyHours())
               .set(PmCapacityPO::getUpdateBy, patch.getUpdateBy())
               .set(PmCapacityPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmCapacityPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmCapacityPO::getId, ids)
               .eq(PmCapacityPO::getDelFlag, NOT_DELETED)
               .set(PmCapacityPO::getDelFlag, DELETED)
               .set(PmCapacityPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
