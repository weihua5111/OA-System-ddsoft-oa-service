package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrEducation;
import org.flowengine.hr.domain.core.repository.HrEducationRepository;
import org.flowengine.infrastructure.hr.mapper.HrEducationMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工教育经历仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrEducationRepositoryImpl implements HrEducationRepository {

    private final HrEducationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrEducation selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrEducation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrEducation::getId, id)
                .eq(HrEducation::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrEducation> selectPage(int pageNum, int pageSize, HrEducation condition) {
        LambdaQueryWrapper<HrEducation> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrEducation::getCreateTime).orderByDesc(HrEducation::getId);
        Page<HrEducation> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrEducation entity) {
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
    public int updateById(HrEducation entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrEducation> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrEducation::getId, entity.getId())
                .eq(HrEducation::getRevision, entity.getRevision())
                .eq(HrEducation::getDelFlag, NOT_DELETED)
                .set(HrEducation::getRevision, entity.getRevision() + 1)
                .set(HrEducation::getUpdateTime, LocalDateTime.now())
                .set(HrEducation::getUserId, entity.getUserId())
                .set(HrEducation::getSchool, entity.getSchool())
                .set(HrEducation::getMajor, entity.getMajor())
                .set(HrEducation::getDegree, entity.getDegree())
                .set(HrEducation::getStartDate, entity.getStartDate())
                .set(HrEducation::getEndDate, entity.getEndDate())
                .set(HrEducation::getRemark, entity.getRemark())
                .set(HrEducation::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrEducation> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrEducation::getId, ids)
                .eq(HrEducation::getDelFlag, NOT_DELETED)
                .set(HrEducation::getDelFlag, DELETED)
                .set(HrEducation::getUpdateBy, operator)
                .set(HrEducation::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrEducation> buildWrapper(HrEducation condition) {
        LambdaQueryWrapper<HrEducation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrEducation::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrEducation::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getSchool()), HrEducation::getSchool, condition.getSchool())
                .eq(StringUtils.isNotBlank(condition.getDegree()), HrEducation::getDegree, condition.getDegree());
        return wrapper;
    }
}
