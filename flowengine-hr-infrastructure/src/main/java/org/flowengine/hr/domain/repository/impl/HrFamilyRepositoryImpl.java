package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrFamily;
import org.flowengine.hr.domain.core.repository.HrFamilyRepository;
import org.flowengine.infrastructure.hr.mapper.HrFamilyMapper;
import org.flowengine.infrastructure.hr.persistence.HrFamilyPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrFamilyConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工家庭成员仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H1：Mapper 挂 HrFamilyPO，经 HrFamilyConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrFamilyRepositoryImpl implements HrFamilyRepository {

    private final HrFamilyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrFamily selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrFamilyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrFamilyPO::getId, id)
                .eq(HrFamilyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrFamilyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrFamily> selectPage(int pageNum, int pageSize, HrFamily condition) {
        LambdaQueryWrapper<HrFamilyPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrFamilyPO::getCreateTime).orderByDesc(HrFamilyPO::getId);
        Page<HrFamilyPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrFamilyConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrFamily entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrFamilyPO po = HrFamilyConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrFamily entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrFamilyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrFamilyPO::getId, entity.getId())
                .eq(HrFamilyPO::getRevision, entity.getRevision())
                .eq(HrFamilyPO::getDelFlag, NOT_DELETED)
                .set(HrFamilyPO::getRevision, entity.getRevision() + 1)
                .set(HrFamilyPO::getUpdateTime, LocalDateTime.now())
                .set(HrFamilyPO::getUserId, entity.getUserId())
                .set(HrFamilyPO::getName, entity.getName())
                .set(HrFamilyPO::getRelation, entity.getRelation())
                .set(HrFamilyPO::getPhone, entity.getPhone())
                .set(HrFamilyPO::getWorkUnit, entity.getWorkUnit())
                .set(HrFamilyPO::getRemark, entity.getRemark())
                .set(HrFamilyPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrFamilyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrFamilyPO::getId, ids)
                .eq(HrFamilyPO::getDelFlag, NOT_DELETED)
                .set(HrFamilyPO::getDelFlag, DELETED)
                .set(HrFamilyPO::getUpdateBy, operator)
                .set(HrFamilyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrFamilyPO> buildWrapper(HrFamily condition) {
        LambdaQueryWrapper<HrFamilyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrFamilyPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrFamilyPO::getUserId, condition.getUserId())
                .like(StringUtils.isNotBlank(condition.getName()), HrFamilyPO::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getRelation()), HrFamilyPO::getRelation, condition.getRelation());
        return wrapper;
    }
}
