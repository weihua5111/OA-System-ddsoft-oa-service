package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.flowengine.infrastructure.hr.mapper.HrOfferMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 录用 Offer 仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * 薪资落区间校验、过期门与 accepted 入职联动由应用层。
 */
@RequiredArgsConstructor
@Repository
public class HrOfferRepositoryImpl implements HrOfferRepository {

    private final HrOfferMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrOffer selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrOffer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOffer::getId, id)
                .eq(HrOffer::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrOffer> selectPage(int pageNum, int pageSize, HrOffer condition) {
        LambdaQueryWrapper<HrOffer> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrOffer::getCreateTime).orderByDesc(HrOffer::getId);
        Page<HrOffer> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrOffer entity) {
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
    public int updateById(HrOffer entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrOffer> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrOffer::getId, entity.getId())
                .eq(HrOffer::getRevision, entity.getRevision())
                .eq(HrOffer::getDelFlag, NOT_DELETED)
                .set(HrOffer::getRevision, entity.getRevision() + 1)
                .set(HrOffer::getUpdateTime, LocalDateTime.now())
                .set(HrOffer::getCandidateId, entity.getCandidateId())
                .set(HrOffer::getPostingId, entity.getPostingId())
                .set(HrOffer::getPostId, entity.getPostId())
                .set(HrOffer::getLevelId, entity.getLevelId())
                .set(HrOffer::getSalary, entity.getSalary())
                .set(HrOffer::getEntryDate, entity.getEntryDate())
                .set(HrOffer::getExpireDate, entity.getExpireDate())
                .set(HrOffer::getStatus, entity.getStatus())
                .set(HrOffer::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrOffer::getRemark, entity.getRemark())
                .set(HrOffer::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrOffer> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrOffer::getId, ids)
                .eq(HrOffer::getDelFlag, NOT_DELETED)
                .set(HrOffer::getDelFlag, DELETED)
                .set(HrOffer::getUpdateBy, operator)
                .set(HrOffer::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrOffer> selectByCandidateId(Long candidateId) {
        if (candidateId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrOffer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOffer::getCandidateId, candidateId)
                .eq(HrOffer::getDelFlag, NOT_DELETED)
                .orderByDesc(HrOffer::getCreateTime)
                .orderByDesc(HrOffer::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrOffer> buildWrapper(HrOffer condition) {
        LambdaQueryWrapper<HrOffer> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrOffer::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getCandidateId() != null, HrOffer::getCandidateId, condition.getCandidateId())
                .eq(condition.getPostingId() != null, HrOffer::getPostingId, condition.getPostingId())
                .eq(condition.getPostId() != null, HrOffer::getPostId, condition.getPostId())
                .eq(condition.getLevelId() != null, HrOffer::getLevelId, condition.getLevelId())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrOffer::getStatus, condition.getStatus())
                .eq(StringUtils.isNotBlank(condition.getProcessInstanceId()), HrOffer::getProcessInstanceId, condition.getProcessInstanceId());
        return wrapper;
    }
}
