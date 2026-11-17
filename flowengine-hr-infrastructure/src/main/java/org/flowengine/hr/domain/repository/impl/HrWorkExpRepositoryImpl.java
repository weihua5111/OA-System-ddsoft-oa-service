package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrWorkExp;
import org.flowengine.hr.domain.core.repository.HrWorkExpRepository;
import org.flowengine.infrastructure.hr.mapper.HrWorkExpMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工工作履历仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrWorkExpRepositoryImpl implements HrWorkExpRepository {

    private final HrWorkExpMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrWorkExp selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrWorkExp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrWorkExp::getId, id)
                .eq(HrWorkExp::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrWorkExp> selectPage(int pageNum, int pageSize, HrWorkExp condition) {
        LambdaQueryWrapper<HrWorkExp> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrWorkExp::getCreateTime).orderByDesc(HrWorkExp::getId);
        Page<HrWorkExp> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrWorkExp entity) {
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
    public int updateById(HrWorkExp entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrWorkExp> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrWorkExp::getId, entity.getId())
                .eq(HrWorkExp::getRevision, entity.getRevision())
                .eq(HrWorkExp::getDelFlag, NOT_DELETED)
                .set(HrWorkExp::getRevision, entity.getRevision() + 1)
                .set(HrWorkExp::getUpdateTime, LocalDateTime.now())
                .set(HrWorkExp::getUserId, entity.getUserId())
                .set(HrWorkExp::getCompany, entity.getCompany())
                .set(HrWorkExp::getPosition, entity.getPosition())
                .set(HrWorkExp::getStartDate, entity.getStartDate())
                .set(HrWorkExp::getEndDate, entity.getEndDate())
                .set(HrWorkExp::getDescription, entity.getDescription())
                .set(HrWorkExp::getRemark, entity.getRemark())
                .set(HrWorkExp::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrWorkExp> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrWorkExp::getId, ids)
                .eq(HrWorkExp::getDelFlag, NOT_DELETED)
                .set(HrWorkExp::getDelFlag, DELETED)
                .set(HrWorkExp::getUpdateBy, operator)
                .set(HrWorkExp::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrWorkExp> buildWrapper(HrWorkExp condition) {
        LambdaQueryWrapper<HrWorkExp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrWorkExp::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrWorkExp::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getCompany()), HrWorkExp::getCompany, condition.getCompany());
        return wrapper;
    }
}
