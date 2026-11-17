package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.infrastructure.hr.mapper.HrSalaryProfileMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定薪档案仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrSalaryProfileRepositoryImpl implements HrSalaryProfileRepository {

    private final HrSalaryProfileMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrSalaryProfile selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSalaryProfile> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryProfile::getId, id)
                .eq(HrSalaryProfile::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSalaryProfile> selectPage(int pageNum, int pageSize, HrSalaryProfile condition) {
        LambdaQueryWrapper<HrSalaryProfile> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSalaryProfile::getCreateTime).orderByDesc(HrSalaryProfile::getId);
        Page<HrSalaryProfile> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrSalaryProfile entity) {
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
    public int updateById(HrSalaryProfile entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryProfile> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSalaryProfile::getId, entity.getId())
                .eq(HrSalaryProfile::getRevision, entity.getRevision())
                .eq(HrSalaryProfile::getDelFlag, NOT_DELETED)
                .set(HrSalaryProfile::getRevision, entity.getRevision() + 1)
                .set(HrSalaryProfile::getUpdateTime, LocalDateTime.now())
                .set(HrSalaryProfile::getUserId, entity.getUserId())
                .set(HrSalaryProfile::getStructureId, entity.getStructureId())
                .set(HrSalaryProfile::getCurrentVersionId, entity.getCurrentVersionId())
                .set(HrSalaryProfile::getRemark, entity.getRemark())
                .set(HrSalaryProfile::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSalaryProfile> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSalaryProfile::getId, ids)
                .eq(HrSalaryProfile::getDelFlag, NOT_DELETED)
                .set(HrSalaryProfile::getDelFlag, DELETED)
                .set(HrSalaryProfile::getUpdateBy, operator)
                .set(HrSalaryProfile::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public HrSalaryProfile selectByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        LambdaQueryWrapper<HrSalaryProfile> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryProfile::getUserId, userId)
                .eq(HrSalaryProfile::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    private LambdaQueryWrapper<HrSalaryProfile> buildWrapper(HrSalaryProfile condition) {
        LambdaQueryWrapper<HrSalaryProfile> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSalaryProfile::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrSalaryProfile::getUserId, condition.getUserId())
                .eq(condition.getStructureId() != null, HrSalaryProfile::getStructureId, condition.getStructureId())
                .eq(condition.getCurrentVersionId() != null, HrSalaryProfile::getCurrentVersionId, condition.getCurrentVersionId());
        return wrapper;
    }
}
