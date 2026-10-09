package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvResourceLeave;
import org.flowengine.reservation.domain.repository.FeRsvResourceLeaveRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvResourceLeaveMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvResourceLeaveConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourceLeavePO;

/**
 * 资源请假仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvResourceLeaveRepositoryImpl implements FeRsvResourceLeaveRepository {

    private final FeRsvResourceLeaveMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<FeRsvResourceLeave> listApprovedOverlapping(Long resourceId, LocalDateTime from, LocalDateTime to) {
        if (resourceId == null || from == null || to == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvResourceLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeavePO::getResourceId, resourceId)
                .eq(FeRsvResourceLeavePO::getStatus, "approved")
                .eq(FeRsvResourceLeavePO::getDelFlag, NOT_DELETED)
                // 重叠判定：start < to 且 end > from，即两个区间有交集。
                // 若漏掉任一个条件，已结束的请假会被当成覆盖未来任意时间窗，
                // 资源会被永久判定为不可用。
                .lt(FeRsvResourceLeavePO::getStartTime, to)
                .gt(FeRsvResourceLeavePO::getEndTime, from)
                .orderByAsc(FeRsvResourceLeavePO::getStartTime);
        return mapper.selectList(wrapper).stream().map(FeRsvResourceLeaveConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvResourceLeave> listByResourceId(Long resourceId, String status) {
        if (resourceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvResourceLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeavePO::getResourceId, resourceId)
                .eq(FeRsvResourceLeavePO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvResourceLeavePO::getStatus, status)
                .orderByDesc(FeRsvResourceLeavePO::getStartTime);
        return mapper.selectList(wrapper).stream().map(FeRsvResourceLeaveConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeRsvResourceLeave> selectPage(int pageNum, int pageSize, Long resourceId, String status) {
        LambdaQueryWrapper<FeRsvResourceLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeavePO::getDelFlag, NOT_DELETED);
        wrapper.eq(resourceId != null, FeRsvResourceLeavePO::getResourceId, resourceId);
        wrapper.eq(StringUtils.isNotBlank(status), FeRsvResourceLeavePO::getStatus, status);
        wrapper.orderByDesc(FeRsvResourceLeavePO::getStartTime);
        Page<FeRsvResourceLeavePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvResourceLeaveConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FeRsvResourceLeave selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvResourceLeavePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeavePO::getId, id)
                .eq(FeRsvResourceLeavePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvResourceLeaveConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeRsvResourceLeave leave) {
        return mapper.insert(FeRsvResourceLeaveConverter.toPO(leave));
    }

    @Override
    public int update(FeRsvResourceLeave leave) {
        return mapper.updateById(FeRsvResourceLeaveConverter.toPO(leave));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvResourceLeavePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvResourceLeavePO::getId, id)
                .eq(FeRsvResourceLeavePO::getDelFlag, NOT_DELETED)
                .set(FeRsvResourceLeavePO::getDelFlag, DELETED)
                .set(FeRsvResourceLeavePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvResourceLeaveConverter.toPO(null), wrapper);
    }
}
