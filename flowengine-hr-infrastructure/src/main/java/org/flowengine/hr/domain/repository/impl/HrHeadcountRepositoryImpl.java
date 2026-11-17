package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.hr.domain.core.repository.HrHeadcountRepository;
import org.flowengine.infrastructure.hr.mapper.HrHeadcountMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事编制（部门×岗位×年度）仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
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
        LambdaQueryWrapper<HrHeadcount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcount::getId, id)
                .eq(HrHeadcount::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrHeadcount> selectPage(int pageNum, int pageSize, HrHeadcount condition) {
        LambdaQueryWrapper<HrHeadcount> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrHeadcount::getCreateTime).orderByDesc(HrHeadcount::getId);
        Page<HrHeadcount> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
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
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrHeadcount entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrHeadcount> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrHeadcount::getId, entity.getId())
                .eq(HrHeadcount::getRevision, entity.getRevision())
                .eq(HrHeadcount::getDelFlag, NOT_DELETED)
                .set(HrHeadcount::getRevision, entity.getRevision() + 1)
                .set(HrHeadcount::getUpdateTime, LocalDateTime.now())
                .set(HrHeadcount::getDeptId, entity.getDeptId())
                .set(HrHeadcount::getPostId, entity.getPostId())
                .set(HrHeadcount::getYear, entity.getYear())
                .set(HrHeadcount::getCount, entity.getCount())
                .set(HrHeadcount::getReason, entity.getReason())
                .set(HrHeadcount::getRemark, entity.getRemark())
                .set(HrHeadcount::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrHeadcount> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrHeadcount::getId, ids)
                .eq(HrHeadcount::getDelFlag, NOT_DELETED)
                .set(HrHeadcount::getDelFlag, DELETED)
                .set(HrHeadcount::getUpdateBy, operator)
                .set(HrHeadcount::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public HrHeadcount selectByDeptPostYear(Long deptId, Long postId, Integer year) {
        if (deptId == null || postId == null || year == null) {
            return null;
        }
        LambdaQueryWrapper<HrHeadcount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcount::getDeptId, deptId)
                .eq(HrHeadcount::getPostId, postId)
                .eq(HrHeadcount::getYear, year)
                .eq(HrHeadcount::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    private LambdaQueryWrapper<HrHeadcount> buildWrapper(HrHeadcount condition) {
        LambdaQueryWrapper<HrHeadcount> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcount::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getDeptId() != null, HrHeadcount::getDeptId, condition.getDeptId())
                .eq(condition.getPostId() != null, HrHeadcount::getPostId, condition.getPostId())
                .eq(condition.getYear() != null, HrHeadcount::getYear, condition.getYear());
        return wrapper;
    }
}
