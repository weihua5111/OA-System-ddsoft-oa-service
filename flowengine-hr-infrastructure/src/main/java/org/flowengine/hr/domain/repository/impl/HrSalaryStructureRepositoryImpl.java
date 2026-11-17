package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.flowengine.infrastructure.hr.mapper.HrSalaryStructureMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 薪资结构仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * itemIds 为 JSON 整块 text，整块读写不作查询过滤。
 */
@RequiredArgsConstructor
@Repository
public class HrSalaryStructureRepositoryImpl implements HrSalaryStructureRepository {

    private final HrSalaryStructureMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrSalaryStructure selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSalaryStructure> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryStructure::getId, id)
                .eq(HrSalaryStructure::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSalaryStructure> selectPage(int pageNum, int pageSize, HrSalaryStructure condition) {
        LambdaQueryWrapper<HrSalaryStructure> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSalaryStructure::getCreateTime).orderByDesc(HrSalaryStructure::getId);
        Page<HrSalaryStructure> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrSalaryStructure entity) {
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
    public int updateById(HrSalaryStructure entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryStructure> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSalaryStructure::getId, entity.getId())
                .eq(HrSalaryStructure::getRevision, entity.getRevision())
                .eq(HrSalaryStructure::getDelFlag, NOT_DELETED)
                .set(HrSalaryStructure::getRevision, entity.getRevision() + 1)
                .set(HrSalaryStructure::getUpdateTime, LocalDateTime.now())
                .set(HrSalaryStructure::getName, entity.getName())
                .set(HrSalaryStructure::getScope, entity.getScope())
                .set(HrSalaryStructure::getItemIds, entity.getItemIds())
                .set(HrSalaryStructure::getRemark, entity.getRemark())
                .set(HrSalaryStructure::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryStructure> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSalaryStructure::getId, ids)
                .eq(HrSalaryStructure::getDelFlag, NOT_DELETED)
                .set(HrSalaryStructure::getDelFlag, DELETED)
                .set(HrSalaryStructure::getUpdateBy, operator)
                .set(HrSalaryStructure::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrSalaryStructure> buildWrapper(HrSalaryStructure condition) {
        LambdaQueryWrapper<HrSalaryStructure> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryStructure::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrSalaryStructure::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getScope()), HrSalaryStructure::getScope, condition.getScope());
        return wrapper;
    }
}
