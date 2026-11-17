package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.hr.domain.core.repository.HrChangeLogRepository;
import org.flowengine.infrastructure.hr.mapper.HrChangeLogMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 人事变更留痕仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件（不加 @TableLogic）。<b>只写不改</b>：不提供 update/deleteByIds。
 */
@RequiredArgsConstructor
@Repository
public class HrChangeLogRepositoryImpl implements HrChangeLogRepository {

    private final HrChangeLogMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public HrChangeLog selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrChangeLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrChangeLog::getId, id)
                .eq(HrChangeLog::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrChangeLog> selectPage(int pageNum, int pageSize, HrChangeLog condition) {
        LambdaQueryWrapper<HrChangeLog> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrChangeLog::getCreateTime).orderByDesc(HrChangeLog::getId);
        Page<HrChangeLog> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long append(HrChangeLog entity) {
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

    private LambdaQueryWrapper<HrChangeLog> buildWrapper(HrChangeLog condition) {
        LambdaQueryWrapper<HrChangeLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrChangeLog::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getEntity()), HrChangeLog::getEntity, condition.getEntity())
                .eq(condition.getEntityId() != null, HrChangeLog::getEntityId, condition.getEntityId())
                .like(StringUtils.isNotBlank(condition.getEntityName()), HrChangeLog::getEntityName, condition.getEntityName())
                .eq(StringUtils.isNotBlank(condition.getField()), HrChangeLog::getField, condition.getField())
                .eq(StringUtils.isNotBlank(condition.getSourceDoc()), HrChangeLog::getSourceDoc, condition.getSourceDoc())
                .eq(StringUtils.isNotBlank(condition.getOperator()), HrChangeLog::getOperator, condition.getOperator());
        return wrapper;
    }
}
