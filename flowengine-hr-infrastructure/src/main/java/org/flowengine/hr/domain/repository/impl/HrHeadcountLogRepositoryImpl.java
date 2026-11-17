package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcountLog;
import org.flowengine.hr.domain.core.repository.HrHeadcountLogRepository;
import org.flowengine.infrastructure.hr.mapper.HrHeadcountLogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 编制调整留痕仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件（不加 @TableLogic）。<b>只写不改</b>：不提供 update/deleteByIds。
 */
@RequiredArgsConstructor
@Repository
public class HrHeadcountLogRepositoryImpl implements HrHeadcountLogRepository {

    private final HrHeadcountLogMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public HrHeadcountLog selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrHeadcountLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcountLog::getId, id)
                .eq(HrHeadcountLog::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrHeadcountLog> selectPage(int pageNum, int pageSize, HrHeadcountLog condition) {
        LambdaQueryWrapper<HrHeadcountLog> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrHeadcountLog::getCreateTime).orderByDesc(HrHeadcountLog::getId);
        Page<HrHeadcountLog> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long append(HrHeadcountLog entity) {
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

    private LambdaQueryWrapper<HrHeadcountLog> buildWrapper(HrHeadcountLog condition) {
        LambdaQueryWrapper<HrHeadcountLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcountLog::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getHeadcountId() != null, HrHeadcountLog::getHeadcountId, condition.getHeadcountId())
                .eq(condition.getDeptId() != null, HrHeadcountLog::getDeptId, condition.getDeptId())
                .eq(condition.getPostId() != null, HrHeadcountLog::getPostId, condition.getPostId())
                .eq(condition.getYear() != null, HrHeadcountLog::getYear, condition.getYear());
        return wrapper;
    }
}
