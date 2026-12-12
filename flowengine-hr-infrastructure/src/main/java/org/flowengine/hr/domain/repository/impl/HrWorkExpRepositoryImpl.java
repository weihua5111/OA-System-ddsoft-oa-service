package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrWorkExp;
import org.flowengine.hr.domain.core.repository.HrWorkExpRepository;
import org.flowengine.infrastructure.hr.mapper.HrWorkExpMapper;
import org.flowengine.infrastructure.hr.persistence.HrWorkExpPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrWorkExpConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工工作履历仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H1：Mapper 挂 HrWorkExpPO，经 HrWorkExpConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrWorkExpPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrWorkExpPO::getId, id)
                .eq(HrWorkExpPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrWorkExpConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrWorkExp> selectPage(int pageNum, int pageSize, HrWorkExp condition) {
        LambdaQueryWrapper<HrWorkExpPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrWorkExpPO::getCreateTime).orderByDesc(HrWorkExpPO::getId);
        Page<HrWorkExpPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrWorkExpConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrWorkExpPO po = HrWorkExpConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrWorkExp entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrWorkExpPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrWorkExpPO::getId, entity.getId())
                .eq(HrWorkExpPO::getRevision, entity.getRevision())
                .eq(HrWorkExpPO::getDelFlag, NOT_DELETED)
                .set(HrWorkExpPO::getRevision, entity.getRevision() + 1)
                .set(HrWorkExpPO::getUpdateTime, LocalDateTime.now())
                .set(HrWorkExpPO::getUserId, entity.getUserId())
                .set(HrWorkExpPO::getCompany, entity.getCompany())
                .set(HrWorkExpPO::getPosition, entity.getPosition())
                .set(HrWorkExpPO::getStartDate, entity.getStartDate())
                .set(HrWorkExpPO::getEndDate, entity.getEndDate())
                .set(HrWorkExpPO::getDescription, entity.getDescription())
                .set(HrWorkExpPO::getRemark, entity.getRemark())
                .set(HrWorkExpPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrWorkExpPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrWorkExpPO::getId, ids)
                .eq(HrWorkExpPO::getDelFlag, NOT_DELETED)
                .set(HrWorkExpPO::getDelFlag, DELETED)
                .set(HrWorkExpPO::getUpdateBy, operator)
                .set(HrWorkExpPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrWorkExpPO> buildWrapper(HrWorkExp condition) {
        LambdaQueryWrapper<HrWorkExpPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrWorkExpPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrWorkExpPO::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getCompany()), HrWorkExpPO::getCompany, condition.getCompany());
        return wrapper;
    }
}
