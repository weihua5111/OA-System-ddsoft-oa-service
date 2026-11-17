package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.infrastructure.hr.mapper.HrSocialEnrollmentMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工参保登记仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 基数年度调整批量操作并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * endMonth 空串=在缴，原样存取不转 null（isNotBlank 条件时空串不作过滤）。
 */
@RequiredArgsConstructor
@Repository
public class HrSocialEnrollmentRepositoryImpl implements HrSocialEnrollmentRepository {

    private final HrSocialEnrollmentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrSocialEnrollment selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrSocialEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialEnrollment::getId, id)
                .eq(HrSocialEnrollment::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrSocialEnrollment> selectPage(int pageNum, int pageSize, HrSocialEnrollment condition) {
        LambdaQueryWrapper<HrSocialEnrollment> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSocialEnrollment::getCreateTime).orderByDesc(HrSocialEnrollment::getId);
        Page<HrSocialEnrollment> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrSocialEnrollment entity) {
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
    public int updateById(HrSocialEnrollment entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSocialEnrollment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSocialEnrollment::getId, entity.getId())
                .eq(HrSocialEnrollment::getRevision, entity.getRevision())
                .eq(HrSocialEnrollment::getDelFlag, NOT_DELETED)
                .set(HrSocialEnrollment::getRevision, entity.getRevision() + 1)
                .set(HrSocialEnrollment::getUpdateTime, LocalDateTime.now())
                .set(HrSocialEnrollment::getUserId, entity.getUserId())
                .set(HrSocialEnrollment::getSchemeId, entity.getSchemeId())
                .set(HrSocialEnrollment::getBase, entity.getBase())
                .set(HrSocialEnrollment::getStartMonth, entity.getStartMonth())
                .set(HrSocialEnrollment::getEndMonth, entity.getEndMonth())
                .set(HrSocialEnrollment::getRemark, entity.getRemark())
                .set(HrSocialEnrollment::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSocialEnrollment> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSocialEnrollment::getId, ids)
                .eq(HrSocialEnrollment::getDelFlag, NOT_DELETED)
                .set(HrSocialEnrollment::getDelFlag, DELETED)
                .set(HrSocialEnrollment::getUpdateBy, operator)
                .set(HrSocialEnrollment::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrSocialEnrollment> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrSocialEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialEnrollment::getUserId, userId)
                .eq(HrSocialEnrollment::getDelFlag, NOT_DELETED)
                .orderByDesc(HrSocialEnrollment::getStartMonth)
                .orderByDesc(HrSocialEnrollment::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrSocialEnrollment> buildWrapper(HrSocialEnrollment condition) {
        LambdaQueryWrapper<HrSocialEnrollment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialEnrollment::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrSocialEnrollment::getUserId, condition.getUserId())
                .eq(condition.getSchemeId() != null, HrSocialEnrollment::getSchemeId, condition.getSchemeId())
                .eq(StringUtils.isNotBlank(condition.getStartMonth()), HrSocialEnrollment::getStartMonth, condition.getStartMonth())
                .eq(StringUtils.isNotBlank(condition.getEndMonth()), HrSocialEnrollment::getEndMonth, condition.getEndMonth());
        return wrapper;
    }
}
