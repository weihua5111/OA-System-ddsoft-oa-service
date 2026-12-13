package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.time.LocalDate;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmLeaveMapper;
import org.flowengine.infrastructure.pm.persistence.PmLeavePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmLeaveConverter;
import org.flowengine.pm.domain.model.entity.PmLeave;
import org.flowengine.pm.domain.repository.PmLeaveRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_leave 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmLeaveRepositoryImpl implements PmLeaveRepository {

    private final PmLeaveMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmLeave selectById(Long id) {
        LambdaQueryWrapper<PmLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmLeavePO::getId, id);
        wrapper.eq(PmLeavePO::getDelFlag, NOT_DELETED);
        return PmLeaveConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmLeave> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmLeavePO::getId, ids);
        wrapper.eq(PmLeavePO::getDelFlag, NOT_DELETED);
        return PmLeaveConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmLeave> selectByCondition(Long userId, Collection<Long> allowedUserIds, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(userId != null, PmLeavePO::getUserId, userId);
        wrapper.in(allowedUserIds != null, PmLeavePO::getUserId, allowedUserIds);
        wrapper.ge(from != null, PmLeavePO::getLeaveDate, from);
        wrapper.le(to != null, PmLeavePO::getLeaveDate, to);
        wrapper.orderByAsc(PmLeavePO::getLeaveDate);
        wrapper.eq(PmLeavePO::getDelFlag, NOT_DELETED);
        return PmLeaveConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmLeave> selectByUserIdsAndDateRange(Collection<Long> userIds, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmLeavePO::getUserId, userIds);
        wrapper.ge(PmLeavePO::getLeaveDate, from).le(PmLeavePO::getLeaveDate, to);
        wrapper.eq(PmLeavePO::getDelFlag, NOT_DELETED);
        return PmLeaveConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByUserIdAndLeaveDate(Long userId, LocalDate leaveDate) {
        LambdaQueryWrapper<PmLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmLeavePO::getUserId, userId).eq(PmLeavePO::getLeaveDate, leaveDate);
        wrapper.eq(PmLeavePO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmLeave entity) {
        PmLeavePO po = PmLeaveConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmLeave patch) {
        LambdaUpdateWrapper<PmLeavePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmLeavePO::getId, patch.getId());
        wrapper.eq(PmLeavePO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getUserId() != null, PmLeavePO::getUserId, patch.getUserId())
               .set(patch.getLeaveDate() != null, PmLeavePO::getLeaveDate, patch.getLeaveDate())
               .set(patch.getHours() != null, PmLeavePO::getHours, patch.getHours())
               .set(patch.getReason() != null, PmLeavePO::getReason, patch.getReason())
               .set(PmLeavePO::getUpdateBy, patch.getUpdateBy())
               .set(PmLeavePO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmLeavePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmLeavePO::getId, ids)
               .eq(PmLeavePO::getDelFlag, NOT_DELETED)
               .set(PmLeavePO::getDelFlag, DELETED)
               .set(PmLeavePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
