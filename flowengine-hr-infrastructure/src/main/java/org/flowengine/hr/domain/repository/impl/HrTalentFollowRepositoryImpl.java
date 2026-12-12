package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import org.flowengine.hr.domain.core.repository.HrTalentFollowRepository;
import org.flowengine.infrastructure.hr.mapper.HrTalentFollowMapper;
import org.flowengine.infrastructure.hr.persistence.HrTalentFollowPO;
import org.flowengine.infrastructure.hr.persistence.converter.HrTalentFollowConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人才库跟进记录仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H1：Mapper 挂 HrTalentFollowPO，经 HrTalentFollowConverter 出入；端口签名与 SQL 口径不变。
 */
@RequiredArgsConstructor
@Repository
public class HrTalentFollowRepositoryImpl implements HrTalentFollowRepository {

    private final HrTalentFollowMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrTalentFollow selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrTalentFollowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalentFollowPO::getId, id)
                .eq(HrTalentFollowPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrTalentFollowConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrTalentFollow> selectPage(int pageNum, int pageSize, HrTalentFollow condition) {
        LambdaQueryWrapper<HrTalentFollowPO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTalentFollowPO::getCreateTime).orderByDesc(HrTalentFollowPO::getId);
        Page<HrTalentFollowPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrTalentFollowConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<HrTalentFollow> selectByTalentIds(List<Long> talentIds) {
        // B4-T4：talent list/detail 聚合装配批量口径——一次 IN 查询防 N+1
        if (talentIds == null || talentIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<HrTalentFollowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(HrTalentFollowPO::getTalentId, talentIds)
                .eq(HrTalentFollowPO::getDelFlag, NOT_DELETED)
                .orderByAsc(HrTalentFollowPO::getFollowTime)
                .orderByAsc(HrTalentFollowPO::getId);
        return mapper.selectList(wrapper).stream().map(HrTalentFollowConverter::toDomain).toList();
    }

    @Override
    public Long insert(HrTalentFollow entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        HrTalentFollowPO po = HrTalentFollowConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrTalentFollow entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalentFollowPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTalentFollowPO::getId, entity.getId())
                .eq(HrTalentFollowPO::getRevision, entity.getRevision())
                .eq(HrTalentFollowPO::getDelFlag, NOT_DELETED)
                .set(HrTalentFollowPO::getRevision, entity.getRevision() + 1)
                .set(HrTalentFollowPO::getUpdateTime, LocalDateTime.now())
                .set(HrTalentFollowPO::getTalentId, entity.getTalentId())
                .set(HrTalentFollowPO::getFollowTime, entity.getFollowTime())
                .set(HrTalentFollowPO::getContent, entity.getContent())
                .set(HrTalentFollowPO::getFollowBy, entity.getFollowBy())
                .set(HrTalentFollowPO::getRemark, entity.getRemark())
                .set(HrTalentFollowPO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalentFollowPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTalentFollowPO::getId, ids)
                .eq(HrTalentFollowPO::getDelFlag, NOT_DELETED)
                .set(HrTalentFollowPO::getDelFlag, DELETED)
                .set(HrTalentFollowPO::getUpdateBy, operator)
                .set(HrTalentFollowPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrTalentFollowPO> buildWrapper(HrTalentFollow condition) {
        LambdaQueryWrapper<HrTalentFollowPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalentFollowPO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getTalentId() != null, HrTalentFollowPO::getTalentId, condition.getTalentId())
                .eq(StringUtils.isNotBlank(condition.getFollowBy()), HrTalentFollowPO::getFollowBy, condition.getFollowBy());
        return wrapper;
    }
}
