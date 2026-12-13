package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.repository.HrRegularizationRepository;
import org.flowengine.infrastructure.hr.mapper.HrRegularizationMapper;
import org.flowengine.infrastructure.hr.persistence.HrRegularizationPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrRegularizationConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 转正单仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H2：Mapper 挂 HrRegularizationPO，经 HrRegularizationConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrRegularizationRepositoryImpl implements HrRegularizationRepository {

    private final HrRegularizationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrRegularization selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrRegularizationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRegularizationPO::getId, id)
                .eq(HrRegularizationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrRegularizationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrRegularization> selectPage(int pageNum, int pageSize, HrRegularization condition) {
        LambdaQueryWrapper<HrRegularizationPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrRegularizationPO::getCreateTime).orderByDesc(HrRegularizationPO::getId);
        Page<HrRegularizationPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrRegularizationConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrRegularization entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrRegularizationPO po = HrRegularizationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrRegularization entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrRegularizationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrRegularizationPO::getId, entity.getId())
                .eq(HrRegularizationPO::getRevision, entity.getRevision())
                .eq(HrRegularizationPO::getDelFlag, NOT_DELETED)
                .set(HrRegularizationPO::getRevision, entity.getRevision() + 1)
                .set(HrRegularizationPO::getUpdateTime, LocalDateTime.now())
                .set(HrRegularizationPO::getUserId, entity.getUserId())
                .set(HrRegularizationPO::getRegularDate, entity.getRegularDate())
                .set(HrRegularizationPO::getNewLevelId, entity.getNewLevelId())
                .set(HrRegularizationPO::getNewSalary, entity.getNewSalary())
                .set(HrRegularizationPO::getSummary, entity.getSummary())
                .set(HrRegularizationPO::getEvaluation, entity.getEvaluation())
                .set(HrRegularizationPO::getApprovalStatus, entity.getApprovalStatus())
                .set(HrRegularizationPO::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrRegularizationPO::getApprovedBy, entity.getApprovedBy())
                .set(HrRegularizationPO::getApprovedTime, entity.getApprovedTime())
                .set(HrRegularizationPO::getApprovalComment, entity.getApprovalComment())
                .set(HrRegularizationPO::getRemark, entity.getRemark())
                .set(HrRegularizationPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrRegularizationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrRegularizationPO::getId, ids)
                .eq(HrRegularizationPO::getDelFlag, NOT_DELETED)
                .set(HrRegularizationPO::getDelFlag, DELETED)
                .set(HrRegularizationPO::getUpdateBy, operator)
                .set(HrRegularizationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrRegularizationPO> buildWrapper(HrRegularization condition) {
        LambdaQueryWrapper<HrRegularizationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrRegularizationPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrRegularizationPO::getUserId, condition.getUserId())
                .eq(condition.getRegularDate() != null, HrRegularizationPO::getRegularDate, condition.getRegularDate())
                .eq(condition.getNewLevelId() != null, HrRegularizationPO::getNewLevelId, condition.getNewLevelId())
                .eq(StringUtils.isNotBlank(condition.getApprovalStatus()), HrRegularizationPO::getApprovalStatus, condition.getApprovalStatus());
        return wrapper;
    }
}
