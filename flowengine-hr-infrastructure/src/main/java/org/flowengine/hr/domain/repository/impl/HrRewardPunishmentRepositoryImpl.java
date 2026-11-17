package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.repository.HrRewardPunishmentRepository;
import org.flowengine.infrastructure.hr.mapper.HrRewardPunishmentMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工奖惩仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrRewardPunishmentRepositoryImpl implements HrRewardPunishmentRepository {

    private final HrRewardPunishmentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrRewardPunishment selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrRewardPunishment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRewardPunishment::getId, id)
                .eq(HrRewardPunishment::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrRewardPunishment> selectPage(int pageNum, int pageSize, HrRewardPunishment condition) {
        LambdaQueryWrapper<HrRewardPunishment> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrRewardPunishment::getCreateTime).orderByDesc(HrRewardPunishment::getId);
        Page<HrRewardPunishment> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrRewardPunishment entity) {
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
    public int updateById(HrRewardPunishment entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrRewardPunishment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrRewardPunishment::getId, entity.getId())
                .eq(HrRewardPunishment::getRevision, entity.getRevision())
                .eq(HrRewardPunishment::getDelFlag, NOT_DELETED)
                .set(HrRewardPunishment::getRevision, entity.getRevision() + 1)
                .set(HrRewardPunishment::getUpdateTime, LocalDateTime.now())
                .set(HrRewardPunishment::getUserId, entity.getUserId())
                .set(HrRewardPunishment::getKind, entity.getKind())
                .set(HrRewardPunishment::getCategory, entity.getCategory())
                .set(HrRewardPunishment::getAmount, entity.getAmount())
                .set(HrRewardPunishment::getLevel, entity.getLevel())
                .set(HrRewardPunishment::getReason, entity.getReason())
                .set(HrRewardPunishment::getEffectDate, entity.getEffectDate())
                .set(HrRewardPunishment::getAttachments, entity.getAttachments())
                .set(HrRewardPunishment::getApprovalStatus, entity.getApprovalStatus())
                .set(HrRewardPunishment::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrRewardPunishment::getApprovedBy, entity.getApprovedBy())
                .set(HrRewardPunishment::getApprovedTime, entity.getApprovedTime())
                .set(HrRewardPunishment::getApprovalComment, entity.getApprovalComment())
                .set(HrRewardPunishment::getRemark, entity.getRemark())
                .set(HrRewardPunishment::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrRewardPunishment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrRewardPunishment::getId, ids)
                .eq(HrRewardPunishment::getDelFlag, NOT_DELETED)
                .set(HrRewardPunishment::getDelFlag, DELETED)
                .set(HrRewardPunishment::getUpdateBy, operator)
                .set(HrRewardPunishment::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrRewardPunishment> buildWrapper(HrRewardPunishment condition) {
        LambdaQueryWrapper<HrRewardPunishment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRewardPunishment::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrRewardPunishment::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getKind()), HrRewardPunishment::getKind, condition.getKind())
                .eq(StringUtils.isNotBlank(condition.getCategory()), HrRewardPunishment::getCategory, condition.getCategory())
                .eq(condition.getEffectDate() != null, HrRewardPunishment::getEffectDate, condition.getEffectDate())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrRewardPunishment::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}
