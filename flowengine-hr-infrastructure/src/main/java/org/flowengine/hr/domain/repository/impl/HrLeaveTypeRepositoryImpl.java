package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.infrastructure.hr.mapper.HrLeaveTypeMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期类型仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrLeaveTypeRepositoryImpl implements HrLeaveTypeRepository {

    private final HrLeaveTypeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrLeaveType selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrLeaveType> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrLeaveType::getId, id)
                .eq(HrLeaveType::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrLeaveType> selectPage(int pageNum, int pageSize, HrLeaveType condition) {
        LambdaQueryWrapper<HrLeaveType> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrLeaveType::getCreateTime).orderByDesc(HrLeaveType::getId);
        Page<HrLeaveType> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrLeaveType entity) {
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
    public int updateById(HrLeaveType entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrLeaveType> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrLeaveType::getId, entity.getId())
                .eq(HrLeaveType::getRevision, entity.getRevision())
                .eq(HrLeaveType::getDelFlag, NOT_DELETED)
                .set(HrLeaveType::getRevision, entity.getRevision() + 1)
                .set(HrLeaveType::getUpdateTime, LocalDateTime.now())
                .set(HrLeaveType::getName, entity.getName())
                .set(HrLeaveType::getPaid, entity.getPaid())
                .set(HrLeaveType::getPayRatio, entity.getPayRatio())
                .set(HrLeaveType::getMinUnit, entity.getMinUnit())
                .set(HrLeaveType::getNeedAttachment, entity.getNeedAttachment())
                .set(HrLeaveType::getAnnualQuota, entity.getAnnualQuota())
                .set(HrLeaveType::getRemark, entity.getRemark())
                .set(HrLeaveType::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrLeaveType> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrLeaveType::getId, ids)
                .eq(HrLeaveType::getDelFlag, NOT_DELETED)
                .set(HrLeaveType::getDelFlag, DELETED)
                .set(HrLeaveType::getUpdateBy, operator)
                .set(HrLeaveType::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrLeaveType> buildWrapper(HrLeaveType condition) {
        LambdaQueryWrapper<HrLeaveType> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrLeaveType::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrLeaveType::getName, condition.getName())
                .eq(condition.getPaid() != null, HrLeaveType::getPaid, condition.getPaid())
                .eq(StringUtils.isNotBlank(condition.getMinUnit()), HrLeaveType::getMinUnit, condition.getMinUnit())
                .eq(condition.getNeedAttachment() != null, HrLeaveType::getNeedAttachment, condition.getNeedAttachment())
                .eq(condition.getAnnualQuota() != null, HrLeaveType::getAnnualQuota, condition.getAnnualQuota());
        return wrapper;
    }
}
