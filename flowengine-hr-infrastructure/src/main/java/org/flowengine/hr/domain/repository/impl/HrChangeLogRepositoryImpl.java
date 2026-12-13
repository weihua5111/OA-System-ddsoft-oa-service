package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.hr.domain.core.repository.HrChangeLogRepository;
import org.flowengine.infrastructure.hr.mapper.HrChangeLogMapper;
import org.flowengine.infrastructure.hr.persistence.HrChangeLogPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrChangeLogConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 人事变更留痕仓储实现。
 * 显式 del_flag 条件（不加 @TableLogic）。<b>只写不改</b>：不提供 update/deleteByIds。
 * M4 H2：Mapper 挂 HrChangeLogPO，经 HrChangeLogConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrChangeLogPO::getId, id)
                .eq(HrChangeLogPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrChangeLogConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrChangeLog> selectPage(int pageNum, int pageSize, HrChangeLog condition) {
        LambdaQueryWrapper<HrChangeLogPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrChangeLogPO::getCreateTime).orderByDesc(HrChangeLogPO::getId);
        Page<HrChangeLogPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrChangeLogConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrChangeLogPO po = HrChangeLogConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    private LambdaQueryWrapper<HrChangeLogPO> buildWrapper(HrChangeLog condition) {
        LambdaQueryWrapper<HrChangeLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrChangeLogPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getEntity()), HrChangeLogPO::getEntity, condition.getEntity())
                .eq(condition.getEntityId() != null, HrChangeLogPO::getEntityId, condition.getEntityId())
                .like(StringUtils.isNotBlank(condition.getEntityName()), HrChangeLogPO::getEntityName, condition.getEntityName())
                .eq(StringUtils.isNotBlank(condition.getField()), HrChangeLogPO::getField, condition.getField())
                .eq(StringUtils.isNotBlank(condition.getSourceDoc()), HrChangeLogPO::getSourceDoc, condition.getSourceDoc())
                .eq(StringUtils.isNotBlank(condition.getOperator()), HrChangeLogPO::getOperator, condition.getOperator());
        return wrapper;
    }
}
