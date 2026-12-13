package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.hr.domain.core.repository.HrHeadcountRepository;
import org.flowengine.infrastructure.hr.mapper.HrHeadcountMapper;
import org.flowengine.infrastructure.hr.persistence.HrHeadcountPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrHeadcountConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事编制（部门×岗位×年度）仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H2：Mapper 挂 HrHeadcountPO，经 HrHeadcountConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrHeadcountRepositoryImpl implements HrHeadcountRepository {

    private final HrHeadcountMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrHeadcount selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrHeadcountPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcountPO::getId, id)
                .eq(HrHeadcountPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrHeadcountConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrHeadcount> selectPage(int pageNum, int pageSize, HrHeadcount condition) {
        LambdaQueryWrapper<HrHeadcountPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrHeadcountPO::getCreateTime).orderByDesc(HrHeadcountPO::getId);
        Page<HrHeadcountPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrHeadcountConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrHeadcount entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrHeadcountPO po = HrHeadcountConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrHeadcount entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrHeadcountPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrHeadcountPO::getId, entity.getId())
                .eq(HrHeadcountPO::getRevision, entity.getRevision())
                .eq(HrHeadcountPO::getDelFlag, NOT_DELETED)
                .set(HrHeadcountPO::getRevision, entity.getRevision() + 1)
                .set(HrHeadcountPO::getUpdateTime, LocalDateTime.now())
                .set(HrHeadcountPO::getDeptId, entity.getDeptId())
                .set(HrHeadcountPO::getPostId, entity.getPostId())
                .set(HrHeadcountPO::getYear, entity.getYear())
                .set(HrHeadcountPO::getCount, entity.getCount())
                .set(HrHeadcountPO::getReason, entity.getReason())
                .set(HrHeadcountPO::getRemark, entity.getRemark())
                .set(HrHeadcountPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrHeadcountPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrHeadcountPO::getId, ids)
                .eq(HrHeadcountPO::getDelFlag, NOT_DELETED)
                .set(HrHeadcountPO::getDelFlag, DELETED)
                .set(HrHeadcountPO::getUpdateBy, operator)
                .set(HrHeadcountPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public HrHeadcount selectByDeptPostYear(Long deptId, Long postId, Integer year) {
        if (deptId == null || postId == null || year == null) {
            return null;
        }
        LambdaQueryWrapper<HrHeadcountPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcountPO::getDeptId, deptId)
                .eq(HrHeadcountPO::getPostId, postId)
                .eq(HrHeadcountPO::getYear, year)
                .eq(HrHeadcountPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrHeadcountConverter.toDomain(mapper.selectOne(wrapper));
    }

    private LambdaQueryWrapper<HrHeadcountPO> buildWrapper(HrHeadcount condition) {
        LambdaQueryWrapper<HrHeadcountPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcountPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getDeptId() != null, HrHeadcountPO::getDeptId, condition.getDeptId())
                .eq(condition.getPostId() != null, HrHeadcountPO::getPostId, condition.getPostId())
                .eq(condition.getYear() != null, HrHeadcountPO::getYear, condition.getYear());
        return wrapper;
    }
}
