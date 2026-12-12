package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
import org.flowengine.hr.domain.payroll.repository.HrTaxDeductionRepository;
import org.flowengine.infrastructure.hr.mapper.HrTaxDeductionMapper;
import org.flowengine.infrastructure.hr.persistence.HrTaxDeductionPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrTaxDeductionConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 个税专项附加扣除仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * 「仅 reviewed=true 且年度匹配参与累计预扣」的过滤由查询条件（reviewed/year）或应用层承接。
 * M4 H1：Mapper 挂 HrTaxDeductionPO，经 HrTaxDeductionConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrTaxDeductionRepositoryImpl implements HrTaxDeductionRepository {

    private final HrTaxDeductionMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrTaxDeduction selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrTaxDeductionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTaxDeductionPO::getId, id)
                .eq(HrTaxDeductionPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrTaxDeductionConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrTaxDeduction> selectPage(int pageNum, int pageSize, HrTaxDeduction condition) {
        LambdaQueryWrapper<HrTaxDeductionPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTaxDeductionPO::getCreateTime).orderByDesc(HrTaxDeductionPO::getId);
        Page<HrTaxDeductionPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrTaxDeductionConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrTaxDeduction entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrTaxDeductionPO po = HrTaxDeductionConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrTaxDeduction entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTaxDeductionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTaxDeductionPO::getId, entity.getId())
                .eq(HrTaxDeductionPO::getRevision, entity.getRevision())
                .eq(HrTaxDeductionPO::getDelFlag, NOT_DELETED)
                .set(HrTaxDeductionPO::getRevision, entity.getRevision() + 1)
                .set(HrTaxDeductionPO::getUpdateTime, LocalDateTime.now())
                .set(HrTaxDeductionPO::getUserId, entity.getUserId())
                .set(HrTaxDeductionPO::getKind, entity.getKind())
                .set(HrTaxDeductionPO::getMonthlyAmount, entity.getMonthlyAmount())
                .set(HrTaxDeductionPO::getYear, entity.getYear())
                .set(HrTaxDeductionPO::getReviewed, entity.getReviewed())
                .set(HrTaxDeductionPO::getRemark, entity.getRemark())
                .set(HrTaxDeductionPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTaxDeductionPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTaxDeductionPO::getId, ids)
                .eq(HrTaxDeductionPO::getDelFlag, NOT_DELETED)
                .set(HrTaxDeductionPO::getDelFlag, DELETED)
                .set(HrTaxDeductionPO::getUpdateBy, operator)
                .set(HrTaxDeductionPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrTaxDeduction> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrTaxDeductionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTaxDeductionPO::getUserId, userId)
                .eq(HrTaxDeductionPO::getDelFlag, NOT_DELETED)
                .orderByDesc(HrTaxDeductionPO::getYear)
                .orderByAsc(HrTaxDeductionPO::getId);
        return mapper.selectList(wrapper).stream().map(HrTaxDeductionConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<HrTaxDeductionPO> buildWrapper(HrTaxDeduction condition) {
        LambdaQueryWrapper<HrTaxDeductionPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTaxDeductionPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrTaxDeductionPO::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getKind()), HrTaxDeductionPO::getKind, condition.getKind())
                .eq(condition.getYear() != null, HrTaxDeductionPO::getYear, condition.getYear())
                .eq(condition.getReviewed() != null, HrTaxDeductionPO::getReviewed, condition.getReviewed());
        return wrapper;
    }
}
