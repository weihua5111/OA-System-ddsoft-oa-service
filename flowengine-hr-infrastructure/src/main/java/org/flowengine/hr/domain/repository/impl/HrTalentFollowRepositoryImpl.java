package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalentFollow;
import org.flowengine.hr.domain.core.repository.HrTalentFollowRepository;
import org.flowengine.infrastructure.hr.mapper.HrTalentFollowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人才库跟进记录仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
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
        LambdaQueryWrapper<HrTalentFollow> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalentFollow::getId, id)
                .eq(HrTalentFollow::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrTalentFollow> selectPage(int pageNum, int pageSize, HrTalentFollow condition) {
        LambdaQueryWrapper<HrTalentFollow> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrTalentFollow::getCreateTime).orderByDesc(HrTalentFollow::getId);
        Page<HrTalentFollow> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<HrTalentFollow> selectByTalentIds(List<Long> talentIds) {
        // 20261117-chenweihua B4-T4：talent list/detail 聚合装配批量口径——一次 IN 查询防 N+1
        if (talentIds == null || talentIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<HrTalentFollow> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(HrTalentFollow::getTalentId, talentIds)
                .eq(HrTalentFollow::getDelFlag, NOT_DELETED)
                .orderByAsc(HrTalentFollow::getFollowTime)
                .orderByAsc(HrTalentFollow::getId);
        return mapper.selectList(wrapper);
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
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrTalentFollow entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalentFollow> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrTalentFollow::getId, entity.getId())
                .eq(HrTalentFollow::getRevision, entity.getRevision())
                .eq(HrTalentFollow::getDelFlag, NOT_DELETED)
                .set(HrTalentFollow::getRevision, entity.getRevision() + 1)
                .set(HrTalentFollow::getUpdateTime, LocalDateTime.now())
                .set(HrTalentFollow::getTalentId, entity.getTalentId())
                .set(HrTalentFollow::getFollowTime, entity.getFollowTime())
                .set(HrTalentFollow::getContent, entity.getContent())
                .set(HrTalentFollow::getFollowBy, entity.getFollowBy())
                .set(HrTalentFollow::getRemark, entity.getRemark())
                .set(HrTalentFollow::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrTalentFollow> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrTalentFollow::getId, ids)
                .eq(HrTalentFollow::getDelFlag, NOT_DELETED)
                .set(HrTalentFollow::getDelFlag, DELETED)
                .set(HrTalentFollow::getUpdateBy, operator)
                .set(HrTalentFollow::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrTalentFollow> buildWrapper(HrTalentFollow condition) {
        LambdaQueryWrapper<HrTalentFollow> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrTalentFollow::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getTalentId() != null, HrTalentFollow::getTalentId, condition.getTalentId())
                .eq(StringUtils.isNotBlank(condition.getFollowBy()), HrTalentFollow::getFollowBy, condition.getFollowBy());
        return wrapper;
    }
}
