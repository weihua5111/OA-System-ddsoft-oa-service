package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.infrastructure.hr.mapper.HrSocialEnrollmentMapper;
import org.flowengine.infrastructure.hr.persistence.HrSocialEnrollmentPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrSocialEnrollmentConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工参保登记仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 基数年度调整批量操作并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * endMonth 空串=在缴，原样存取不转 null（isNotBlank 条件时空串不作过滤）。
 * M4 H2：Mapper 挂 HrSocialEnrollmentPO，经 HrSocialEnrollmentConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrSocialEnrollmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialEnrollmentPO::getId, id)
                .eq(HrSocialEnrollmentPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrSocialEnrollmentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrSocialEnrollment> selectPage(int pageNum, int pageSize, HrSocialEnrollment condition) {
        LambdaQueryWrapper<HrSocialEnrollmentPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrSocialEnrollmentPO::getCreateTime).orderByDesc(HrSocialEnrollmentPO::getId);
        Page<HrSocialEnrollmentPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrSocialEnrollmentConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrSocialEnrollmentPO po = HrSocialEnrollmentConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrSocialEnrollment entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrSocialEnrollmentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrSocialEnrollmentPO::getId, entity.getId())
                .eq(HrSocialEnrollmentPO::getRevision, entity.getRevision())
                .eq(HrSocialEnrollmentPO::getDelFlag, NOT_DELETED)
                .set(HrSocialEnrollmentPO::getRevision, entity.getRevision() + 1)
                .set(HrSocialEnrollmentPO::getUpdateTime, LocalDateTime.now())
                .set(HrSocialEnrollmentPO::getUserId, entity.getUserId())
                .set(HrSocialEnrollmentPO::getSchemeId, entity.getSchemeId())
                .set(HrSocialEnrollmentPO::getBase, entity.getBase())
                .set(HrSocialEnrollmentPO::getStartMonth, entity.getStartMonth())
                .set(HrSocialEnrollmentPO::getEndMonth, entity.getEndMonth())
                .set(HrSocialEnrollmentPO::getRemark, entity.getRemark())
                .set(HrSocialEnrollmentPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrSocialEnrollmentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrSocialEnrollmentPO::getId, ids)
                .eq(HrSocialEnrollmentPO::getDelFlag, NOT_DELETED)
                .set(HrSocialEnrollmentPO::getDelFlag, DELETED)
                .set(HrSocialEnrollmentPO::getUpdateBy, operator)
                .set(HrSocialEnrollmentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrSocialEnrollment> selectByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrSocialEnrollmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialEnrollmentPO::getUserId, userId)
                .eq(HrSocialEnrollmentPO::getDelFlag, NOT_DELETED)
                .orderByDesc(HrSocialEnrollmentPO::getStartMonth)
                .orderByDesc(HrSocialEnrollmentPO::getId);
        return mapper.selectList(wrapper).stream().map(HrSocialEnrollmentConverter::toDomain).toList();
    }

    private LambdaQueryWrapper<HrSocialEnrollmentPO> buildWrapper(HrSocialEnrollment condition) {
        LambdaQueryWrapper<HrSocialEnrollmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrSocialEnrollmentPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrSocialEnrollmentPO::getUserId, condition.getUserId())
                .eq(condition.getSchemeId() != null, HrSocialEnrollmentPO::getSchemeId, condition.getSchemeId())
                .eq(StringUtils.isNotBlank(condition.getStartMonth()), HrSocialEnrollmentPO::getStartMonth, condition.getStartMonth())
                .eq(StringUtils.isNotBlank(condition.getEndMonth()), HrSocialEnrollmentPO::getEndMonth, condition.getEndMonth());
        return wrapper;
    }
}
