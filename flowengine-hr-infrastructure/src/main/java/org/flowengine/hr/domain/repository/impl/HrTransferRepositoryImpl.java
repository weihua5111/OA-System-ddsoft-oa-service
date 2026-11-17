package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTransfer;
import org.flowengine.hr.domain.core.repository.HrTransferRepository;
import org.flowengine.infrastructure.hr.mapper.HrTransferMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 异动单（调部门/调岗/调级/调薪/兼岗）仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrTransferRepositoryImpl implements HrTransferRepository {

    private final HrTransferMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrTransfer selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrTransfer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTransfer::getId, id)
                .eq(HrTransfer::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrTransfer> selectPage(int pageNum, int pageSize, HrTransfer condition) {
        LambdaQueryWrapper<HrTransfer> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTransfer::getCreateTime).orderByDesc(HrTransfer::getId);
        Page<HrTransfer> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrTransfer entity) {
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
    public int updateById(HrTransfer entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTransfer> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTransfer::getId, entity.getId())
                .eq(HrTransfer::getRevision, entity.getRevision())
                .eq(HrTransfer::getDelFlag, NOT_DELETED)
                .set(HrTransfer::getRevision, entity.getRevision() + 1)
                .set(HrTransfer::getUpdateTime, LocalDateTime.now())
                .set(HrTransfer::getUserId, entity.getUserId())
                .set(HrTransfer::getTypes, entity.getTypes())
                .set(HrTransfer::getBeforeData, entity.getBeforeData())
                .set(HrTransfer::getAfterData, entity.getAfterData())
                .set(HrTransfer::getEffectDate, entity.getEffectDate())
                .set(HrTransfer::getReason, entity.getReason())
                .set(HrTransfer::getApprovalStatus, entity.getApprovalStatus())
                .set(HrTransfer::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrTransfer::getApprovedBy, entity.getApprovedBy())
                .set(HrTransfer::getApprovedTime, entity.getApprovedTime())
                .set(HrTransfer::getApprovalComment, entity.getApprovalComment())
                .set(HrTransfer::getRemark, entity.getRemark())
                .set(HrTransfer::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTransfer> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTransfer::getId, ids)
                .eq(HrTransfer::getDelFlag, NOT_DELETED)
                .set(HrTransfer::getDelFlag, DELETED)
                .set(HrTransfer::getUpdateBy, operator)
                .set(HrTransfer::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrTransfer> buildWrapper(HrTransfer condition) {
        LambdaQueryWrapper<HrTransfer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTransfer::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrTransfer::getUserId, condition.getUserId())
                .eq(condition.getEffectDate() != null, HrTransfer::getEffectDate, condition.getEffectDate())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrTransfer::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}
