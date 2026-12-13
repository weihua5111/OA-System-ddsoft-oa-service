package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.hr.domain.core.repository.HrOffboardingRepository;
import org.flowengine.infrastructure.hr.mapper.HrOffboardingMapper;
import org.flowengine.infrastructure.hr.persistence.HrOffboardingPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrOffboardingConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 离职单仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H2：Mapper 挂 HrOffboardingPO，经 HrOffboardingConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrOffboardingRepositoryImpl implements HrOffboardingRepository {

    private final HrOffboardingMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrOffboarding selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrOffboardingPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOffboardingPO::getId, id)
                .eq(HrOffboardingPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrOffboardingConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrOffboarding> selectPage(int pageNum, int pageSize, HrOffboarding condition) {
        LambdaQueryWrapper<HrOffboardingPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrOffboardingPO::getCreateTime).orderByDesc(HrOffboardingPO::getId);
        Page<HrOffboardingPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrOffboardingConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrOffboarding entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrOffboardingPO po = HrOffboardingConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrOffboarding entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrOffboardingPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrOffboardingPO::getId, entity.getId())
                .eq(HrOffboardingPO::getRevision, entity.getRevision())
                .eq(HrOffboardingPO::getDelFlag, NOT_DELETED)
                .set(HrOffboardingPO::getRevision, entity.getRevision() + 1)
                .set(HrOffboardingPO::getUpdateTime, LocalDateTime.now())
                .set(HrOffboardingPO::getUserId, entity.getUserId())
                .set(HrOffboardingPO::getType, entity.getType())
                .set(HrOffboardingPO::getLastWorkDate, entity.getLastWorkDate())
                .set(HrOffboardingPO::getReason, entity.getReason())
                .set(HrOffboardingPO::getHandover, entity.getHandover())
                .set(HrOffboardingPO::getSettlementDays, entity.getSettlementDays())
                .set(HrOffboardingPO::getAttachments, entity.getAttachments())
                .set(HrOffboardingPO::getApprovalStatus, entity.getApprovalStatus())
                .set(HrOffboardingPO::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrOffboardingPO::getApprovedBy, entity.getApprovedBy())
                .set(HrOffboardingPO::getApprovedTime, entity.getApprovedTime())
                .set(HrOffboardingPO::getApprovalComment, entity.getApprovalComment())
                .set(HrOffboardingPO::getRemark, entity.getRemark())
                .set(HrOffboardingPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrOffboardingPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrOffboardingPO::getId, ids)
                .eq(HrOffboardingPO::getDelFlag, NOT_DELETED)
                .set(HrOffboardingPO::getDelFlag, DELETED)
                .set(HrOffboardingPO::getUpdateBy, operator)
                .set(HrOffboardingPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrOffboardingPO> buildWrapper(HrOffboarding condition) {
        LambdaQueryWrapper<HrOffboardingPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOffboardingPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrOffboardingPO::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getType()), HrOffboardingPO::getType, condition.getType())
                .eq(condition.getLastWorkDate() != null, HrOffboardingPO::getLastWorkDate, condition.getLastWorkDate())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrOffboardingPO::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}
