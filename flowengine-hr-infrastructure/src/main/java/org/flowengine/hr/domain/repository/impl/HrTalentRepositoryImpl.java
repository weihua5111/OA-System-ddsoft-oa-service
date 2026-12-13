package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalent;
import org.flowengine.hr.domain.core.repository.HrTalentRepository;
import org.flowengine.infrastructure.hr.mapper.HrTalentMapper;
import org.flowengine.infrastructure.hr.persistence.HrTalentPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrTalentConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人才库仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H2：Mapper 挂 HrTalentPO，经 HrTalentConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrTalentRepositoryImpl implements HrTalentRepository {

    private final HrTalentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrTalent selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrTalentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalentPO::getId, id)
                .eq(HrTalentPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrTalentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrTalent> selectPage(int pageNum, int pageSize, HrTalent condition) {
        LambdaQueryWrapper<HrTalentPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTalentPO::getCreateTime).orderByDesc(HrTalentPO::getId);
        Page<HrTalentPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrTalentConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrTalent entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrTalentPO po = HrTalentConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrTalent entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTalentPO::getId, entity.getId())
                .eq(HrTalentPO::getRevision, entity.getRevision())
                .eq(HrTalentPO::getDelFlag, NOT_DELETED)
                .set(HrTalentPO::getRevision, entity.getRevision() + 1)
                .set(HrTalentPO::getUpdateTime, LocalDateTime.now())
                .set(HrTalentPO::getName, entity.getName())
                .set(HrTalentPO::getSource, entity.getSource())
                .set(HrTalentPO::getUserId, entity.getUserId())
                .set(HrTalentPO::getTags, entity.getTags())
                .set(HrTalentPO::getPerformance, entity.getPerformance())
                .set(HrTalentPO::getPotential, entity.getPotential())
                .set(HrTalentPO::getRemark, entity.getRemark())
                .set(HrTalentPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTalentPO::getId, ids)
                .eq(HrTalentPO::getDelFlag, NOT_DELETED)
                .set(HrTalentPO::getDelFlag, DELETED)
                .set(HrTalentPO::getUpdateBy, operator)
                .set(HrTalentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrTalentPO> buildWrapper(HrTalent condition) {
        LambdaQueryWrapper<HrTalentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalentPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .like(StringUtils.isNotBlank(condition.getName()), HrTalentPO::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getSource()), HrTalentPO::getSource, condition.getSource())
                .eq(condition.getUserId() != null, HrTalentPO::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getPerformance()), HrTalentPO::getPerformance, condition.getPerformance())
                .eq(StringUtils.isNotBlank(condition.getPotential()), HrTalentPO::getPotential, condition.getPotential());
        return wrapper;
    }
}
