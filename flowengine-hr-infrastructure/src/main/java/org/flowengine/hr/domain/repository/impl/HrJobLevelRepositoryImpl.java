package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrJobLevel;
import org.flowengine.hr.domain.core.repository.HrJobLevelRepository;
import org.flowengine.infrastructure.hr.mapper.HrJobLevelMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事职级仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrJobLevelRepositoryImpl implements HrJobLevelRepository {

    private final HrJobLevelMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrJobLevel selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrJobLevel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrJobLevel::getId, id)
                .eq(HrJobLevel::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrJobLevel> selectPage(int pageNum, int pageSize, HrJobLevel condition) {
        LambdaQueryWrapper<HrJobLevel> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrJobLevel::getCreateTime).orderByDesc(HrJobLevel::getId);
        Page<HrJobLevel> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrJobLevel entity) {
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
    public int updateById(HrJobLevel entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrJobLevel> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrJobLevel::getId, entity.getId())
                .eq(HrJobLevel::getRevision, entity.getRevision())
                .eq(HrJobLevel::getDelFlag, NOT_DELETED)
                .set(HrJobLevel::getRevision, entity.getRevision() + 1)
                .set(HrJobLevel::getUpdateTime, LocalDateTime.now())
                .set(HrJobLevel::getCode, entity.getCode())
                .set(HrJobLevel::getName, entity.getName())
                .set(HrJobLevel::getSequence, entity.getSequence())
                .set(HrJobLevel::getSalaryMin, entity.getSalaryMin())
                .set(HrJobLevel::getSalaryMax, entity.getSalaryMax())
                .set(HrJobLevel::getRemark, entity.getRemark())
                .set(HrJobLevel::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrJobLevel> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrJobLevel::getId, ids)
                .eq(HrJobLevel::getDelFlag, NOT_DELETED)
                .set(HrJobLevel::getDelFlag, DELETED)
                .set(HrJobLevel::getUpdateBy, operator)
                .set(HrJobLevel::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrJobLevel> buildWrapper(HrJobLevel condition) {
        LambdaQueryWrapper<HrJobLevel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrJobLevel::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getCode()), HrJobLevel::getCode, condition.getCode())
                .like(StringUtils.isNotBlank(condition.getName()), HrJobLevel::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getSequence()), HrJobLevel::getSequence, condition.getSequence());
        return wrapper;
    }
}
