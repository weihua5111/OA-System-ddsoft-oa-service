package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrTaxDeduction;
import org.flowengine.hr.domain.payroll.repository.HrTaxDeductionRepository;
import org.flowengine.infrastructure.hr.mapper.HrTaxDeductionMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 个税专项附加扣除仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * 「仅 reviewed=true 且年度匹配参与累计预扣」的过滤由查询条件（reviewed/year）或应用层承接。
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
        LambdaQueryWrapper<HrTaxDeduction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTaxDeduction::getId, id)
                .eq(HrTaxDeduction::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrTaxDeduction> selectPage(int pageNum, int pageSize, HrTaxDeduction condition) {
        LambdaQueryWrapper<HrTaxDeduction> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTaxDeduction::getCreateTime).orderByDesc(HrTaxDeduction::getId);
        Page<HrTaxDeduction> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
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
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrTaxDeduction entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTaxDeduction> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTaxDeduction::getId, entity.getId())
                .eq(HrTaxDeduction::getRevision, entity.getRevision())
                .eq(HrTaxDeduction::getDelFlag, NOT_DELETED)
                .set(HrTaxDeduction::getRevision, entity.getRevision() + 1)
                .set(HrTaxDeduction::getUpdateTime, LocalDateTime.now())
                .set(HrTaxDeduction::getUserId, entity.getUserId())
                .set(HrTaxDeduction::getKind, entity.getKind())
                .set(HrTaxDeduction::getMonthlyAmount, entity.getMonthlyAmount())
                .set(HrTaxDeduction::getYear, entity.getYear())
                .set(HrTaxDeduction::getReviewed, entity.getReviewed())
                .set(HrTaxDeduction::getRemark, entity.getRemark())
                .set(HrTaxDeduction::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTaxDeduction> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTaxDeduction::getId, ids)
                .eq(HrTaxDeduction::getDelFlag, NOT_DELETED)
                .set(HrTaxDeduction::getDelFlag, DELETED)
                .set(HrTaxDeduction::getUpdateBy, operator)
                .set(HrTaxDeduction::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrTaxDeduction> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrTaxDeduction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTaxDeduction::getUserId, userId)
                .eq(HrTaxDeduction::getDelFlag, NOT_DELETED)
                .orderByDesc(HrTaxDeduction::getYear)
                .orderByAsc(HrTaxDeduction::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrTaxDeduction> buildWrapper(HrTaxDeduction condition) {
        LambdaQueryWrapper<HrTaxDeduction> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTaxDeduction::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrTaxDeduction::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getKind()), HrTaxDeduction::getKind, condition.getKind())
                .eq(condition.getYear() != null, HrTaxDeduction::getYear, condition.getYear())
                .eq(condition.getReviewed() != null, HrTaxDeduction::getReviewed, condition.getReviewed());
        return wrapper;
    }
}
