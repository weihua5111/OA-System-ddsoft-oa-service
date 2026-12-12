package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrEducation;
import org.flowengine.hr.domain.core.repository.HrEducationRepository;
import org.flowengine.infrastructure.hr.mapper.HrEducationMapper;
import org.flowengine.infrastructure.hr.persistence.HrEducationPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrEducationConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工教育经历仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H1：Mapper 挂 HrEducationPO，经 HrEducationConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrEducationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrEducationPO::getId, id)
                .eq(HrEducationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrEducationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrEducation> selectPage(int pageNum, int pageSize, HrEducation condition) {
        LambdaQueryWrapper<HrEducationPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrEducationPO::getCreateTime).orderByDesc(HrEducationPO::getId);
        Page<HrEducationPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrEducationConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrEducationPO po = HrEducationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrEducation entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrEducationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrEducationPO::getId, entity.getId())
                .eq(HrEducationPO::getRevision, entity.getRevision())
                .eq(HrEducationPO::getDelFlag, NOT_DELETED)
                .set(HrEducationPO::getRevision, entity.getRevision() + 1)
                .set(HrEducationPO::getUpdateTime, LocalDateTime.now())
                .set(HrEducationPO::getUserId, entity.getUserId())
                .set(HrEducationPO::getSchool, entity.getSchool())
                .set(HrEducationPO::getMajor, entity.getMajor())
                .set(HrEducationPO::getDegree, entity.getDegree())
                .set(HrEducationPO::getStartDate, entity.getStartDate())
                .set(HrEducationPO::getEndDate, entity.getEndDate())
                .set(HrEducationPO::getRemark, entity.getRemark())
                .set(HrEducationPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrEducationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrEducationPO::getId, ids)
                .eq(HrEducationPO::getDelFlag, NOT_DELETED)
                .set(HrEducationPO::getDelFlag, DELETED)
                .set(HrEducationPO::getUpdateBy, operator)
                .set(HrEducationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrEducationPO> buildWrapper(HrEducation condition) {
        LambdaQueryWrapper<HrEducationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrEducationPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrEducationPO::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getSchool()), HrEducationPO::getSchool, condition.getSchool())
                .eq(StringUtils.isNotBlank(condition.getDegree()), HrEducationPO::getDegree, condition.getDegree());
        return wrapper;
    }
}
