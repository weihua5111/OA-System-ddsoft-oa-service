package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcountLog;
import org.flowengine.hr.domain.core.repository.HrHeadcountLogRepository;
import org.flowengine.infrastructure.hr.mapper.HrHeadcountLogMapper;
import org.flowengine.infrastructure.hr.persistence.HrHeadcountLogPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrHeadcountLogConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 编制调整留痕仓储实现。
 * 显式 del_flag 条件（不加 @TableLogic）。<b>只写不改</b>：不提供 update/deleteByIds。
 * M4 H1：Mapper 挂 HrHeadcountLogPO，经 HrHeadcountLogConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrHeadcountLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcountLogPO::getId, id)
                .eq(HrHeadcountLogPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrHeadcountLogConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrHeadcountLog> selectPage(int pageNum, int pageSize, HrHeadcountLog condition) {
        LambdaQueryWrapper<HrHeadcountLogPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrHeadcountLogPO::getCreateTime).orderByDesc(HrHeadcountLogPO::getId);
        Page<HrHeadcountLogPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrHeadcountLogConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrHeadcountLogPO po = HrHeadcountLogConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    private LambdaQueryWrapper<HrHeadcountLogPO> buildWrapper(HrHeadcountLog condition) {
        LambdaQueryWrapper<HrHeadcountLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrHeadcountLogPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getHeadcountId() != null, HrHeadcountLogPO::getHeadcountId, condition.getHeadcountId())
                .eq(condition.getDeptId() != null, HrHeadcountLogPO::getDeptId, condition.getDeptId())
                .eq(condition.getPostId() != null, HrHeadcountLogPO::getPostId, condition.getPostId())
                .eq(condition.getYear() != null, HrHeadcountLogPO::getYear, condition.getYear());
        return wrapper;
    }
}
