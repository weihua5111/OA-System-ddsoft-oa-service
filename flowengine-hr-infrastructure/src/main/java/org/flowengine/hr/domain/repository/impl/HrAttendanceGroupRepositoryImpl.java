package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceGroupRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrAttendanceGroupMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤组仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改；member_ids/dept_ids JSON 整块 String 透传。
 */
@RequiredArgsConstructor
@Repository
public class HrAttendanceGroupRepositoryImpl implements HrAttendanceGroupRepository {

    private final HrAttendanceGroupMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrAttendanceGroup selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrAttendanceGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceGroup::getId, id)
                .eq(HrAttendanceGroup::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrAttendanceGroup> selectPage(int pageNum, int pageSize, HrAttendanceGroup condition) {
        LambdaQueryWrapper<HrAttendanceGroup> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrAttendanceGroup::getCreateTime).orderByDesc(HrAttendanceGroup::getId);
        Page<HrAttendanceGroup> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrAttendanceGroup entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrAttendanceGroup entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttendanceGroup> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrAttendanceGroup::getId, entity.getId())
                .eq(HrAttendanceGroup::getRevision, entity.getRevision())
                .eq(HrAttendanceGroup::getDelFlag, NOT_DELETED)
                .set(HrAttendanceGroup::getRevision, entity.getRevision() + 1)
                .set(HrAttendanceGroup::getUpdateTime, LocalDateTime.now())
                .set(HrAttendanceGroup::getName, entity.getName())
                .set(HrAttendanceGroup::getKind, entity.getKind())
                .set(HrAttendanceGroup::getMemberIds, entity.getMemberIds())
                .set(HrAttendanceGroup::getDeptIds, entity.getDeptIds())
                .set(HrAttendanceGroup::getShiftId, entity.getShiftId())
                .set(HrAttendanceGroup::getOvertimeEnabled, entity.getOvertimeEnabled())
                .set(HrAttendanceGroup::getRemark, entity.getRemark())
                .set(HrAttendanceGroup::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttendanceGroup> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrAttendanceGroup::getId, ids)
                .eq(HrAttendanceGroup::getDelFlag, NOT_DELETED)
                .set(HrAttendanceGroup::getDelFlag, DELETED)
                .set(HrAttendanceGroup::getUpdateBy, operator)
                .set(HrAttendanceGroup::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrAttendanceGroup> buildWrapper(HrAttendanceGroup condition) {
        LambdaQueryWrapper<HrAttendanceGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttendanceGroup::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrAttendanceGroup::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getKind()), HrAttendanceGroup::getKind, condition.getKind())
                .eq(condition.getShiftId() != null, HrAttendanceGroup::getShiftId, condition.getShiftId())
                .eq(condition.getOvertimeEnabled() != null, HrAttendanceGroup::getOvertimeEnabled, condition.getOvertimeEnabled());
        return wrapper;
    }
}
