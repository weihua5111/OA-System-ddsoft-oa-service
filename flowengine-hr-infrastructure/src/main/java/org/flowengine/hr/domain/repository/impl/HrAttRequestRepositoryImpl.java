package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrAttRequestMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤单据仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改；
 * 契约 status 落 approval_status 列；attachments JSON 整块 String 透传。
 */
@RequiredArgsConstructor
@Repository
public class HrAttRequestRepositoryImpl implements HrAttRequestRepository {

    private final HrAttRequestMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrAttRequest selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrAttRequest> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttRequest::getId, id)
                .eq(HrAttRequest::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrAttRequest> selectPage(int pageNum, int pageSize, HrAttRequest condition) {
        LambdaQueryWrapper<HrAttRequest> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrAttRequest::getCreateTime).orderByDesc(HrAttRequest::getId);
        Page<HrAttRequest> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrAttRequest entity) {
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
    public int updateById(HrAttRequest entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttRequest> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrAttRequest::getId, entity.getId())
                .eq(HrAttRequest::getRevision, entity.getRevision())
                .eq(HrAttRequest::getDelFlag, NOT_DELETED)
                .set(HrAttRequest::getRevision, entity.getRevision() + 1)
                .set(HrAttRequest::getUpdateTime, LocalDateTime.now())
                .set(HrAttRequest::getKind, entity.getKind())
                .set(HrAttRequest::getUserId, entity.getUserId())
                .set(HrAttRequest::getLeaveTypeId, entity.getLeaveTypeId())
                .set(HrAttRequest::getStartTime, entity.getStartTime())
                .set(HrAttRequest::getEndTime, entity.getEndTime())
                .set(HrAttRequest::getHours, entity.getHours())
                .set(HrAttRequest::getReason, entity.getReason())
                .set(HrAttRequest::getAgentId, entity.getAgentId())
                .set(HrAttRequest::getOvertimeRate, entity.getOvertimeRate())
                .set(HrAttRequest::getCompensatory, entity.getCompensatory())
                .set(HrAttRequest::getAttachments, entity.getAttachments())
                .set(HrAttRequest::getApprovalStatus, entity.getApprovalStatus())
                .set(HrAttRequest::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrAttRequest::getApprovedBy, entity.getApprovedBy())
                .set(HrAttRequest::getApprovedTime, entity.getApprovedTime())
                .set(HrAttRequest::getApprovalComment, entity.getApprovalComment())
                .set(HrAttRequest::getRemark, entity.getRemark())
                .set(HrAttRequest::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrAttRequest> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrAttRequest::getId, ids)
                .eq(HrAttRequest::getDelFlag, NOT_DELETED)
                .set(HrAttRequest::getDelFlag, DELETED)
                .set(HrAttRequest::getUpdateBy, operator)
                .set(HrAttRequest::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrAttRequest> selectByUserKindStatus(Long userId, String kind, String status) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrAttRequest> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttRequest::getUserId, userId)
                .eq(StringUtils.isNotBlank(kind), HrAttRequest::getKind, kind)
                .eq(StringUtils.isNotBlank(status), HrAttRequest::getApprovalStatus, status)
                .eq(HrAttRequest::getDelFlag, NOT_DELETED)
                .orderByDesc(HrAttRequest::getCreateTime)
                .orderByDesc(HrAttRequest::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrAttRequest> buildWrapper(HrAttRequest condition) {
        LambdaQueryWrapper<HrAttRequest> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrAttRequest::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getKind()), HrAttRequest::getKind, condition.getKind())
                .eq(condition.getUserId() != null, HrAttRequest::getUserId, condition.getUserId())
                .eq(condition.getLeaveTypeId() != null, HrAttRequest::getLeaveTypeId, condition.getLeaveTypeId())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrAttRequest::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}
