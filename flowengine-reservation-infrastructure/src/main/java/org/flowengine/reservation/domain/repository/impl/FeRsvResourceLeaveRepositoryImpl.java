package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvResourceLeave;
import org.flowengine.reservation.domain.repository.FeRsvResourceLeaveRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvResourceLeaveMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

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
        LambdaQueryWrapper<FeRsvResourceLeave> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeave::getResourceId, resourceId)
                .eq(FeRsvResourceLeave::getStatus, "approved")
                .eq(FeRsvResourceLeave::getDelFlag, NOT_DELETED)
                // 重叠判定：start < to 且 end > from，即两个区间有交集。
                // 若漏掉任一个条件，已结束的请假会被当成覆盖未来任意时间窗，
                // 资源会被永久判定为不可用。
                .lt(FeRsvResourceLeave::getStartTime, to)
                .gt(FeRsvResourceLeave::getEndTime, from)
                .orderByAsc(FeRsvResourceLeave::getStartTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvResourceLeave> listByResourceId(Long resourceId, String status) {
        if (resourceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvResourceLeave> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeave::getResourceId, resourceId)
                .eq(FeRsvResourceLeave::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(status), FeRsvResourceLeave::getStatus, status)
                .orderByDesc(FeRsvResourceLeave::getStartTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<FeRsvResourceLeave> selectPage(IPage<FeRsvResourceLeave> page, Long resourceId, String status) {
        LambdaQueryWrapper<FeRsvResourceLeave> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeave::getDelFlag, NOT_DELETED);
        wrapper.eq(resourceId != null, FeRsvResourceLeave::getResourceId, resourceId);
        wrapper.eq(StringUtils.isNotBlank(status), FeRsvResourceLeave::getStatus, status);
        wrapper.orderByDesc(FeRsvResourceLeave::getStartTime);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public FeRsvResourceLeave selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvResourceLeave> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvResourceLeave::getId, id)
                .eq(FeRsvResourceLeave::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(FeRsvResourceLeave leave) {
        return mapper.insert(leave);
    }

    @Override
    public int update(FeRsvResourceLeave leave) {
        return mapper.updateById(leave);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvResourceLeave> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvResourceLeave::getId, id)
                .eq(FeRsvResourceLeave::getDelFlag, NOT_DELETED)
                .set(FeRsvResourceLeave::getDelFlag, DELETED)
                .set(FeRsvResourceLeave::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
