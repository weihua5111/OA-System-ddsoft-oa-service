package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.infrastructure.hr.mapper.HrInterviewMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 面试记录仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * scores 为 JSON 整块 text，整块读写不作查询过滤。
 */
@RequiredArgsConstructor
@Repository
public class HrInterviewRepositoryImpl implements HrInterviewRepository {

    private final HrInterviewMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrInterview selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrInterview> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrInterview::getId, id)
                .eq(HrInterview::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrInterview> selectPage(int pageNum, int pageSize, HrInterview condition) {
        LambdaQueryWrapper<HrInterview> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrInterview::getCreateTime).orderByDesc(HrInterview::getId);
        Page<HrInterview> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrInterview entity) {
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
    public int updateById(HrInterview entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrInterview> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrInterview::getId, entity.getId())
                .eq(HrInterview::getRevision, entity.getRevision())
                .eq(HrInterview::getDelFlag, NOT_DELETED)
                .set(HrInterview::getRevision, entity.getRevision() + 1)
                .set(HrInterview::getUpdateTime, LocalDateTime.now())
                .set(HrInterview::getCandidateId, entity.getCandidateId())
                .set(HrInterview::getPostingId, entity.getPostingId())
                .set(HrInterview::getRound, entity.getRound())
                .set(HrInterview::getInterviewerId, entity.getInterviewerId())
                .set(HrInterview::getInterviewTime, entity.getInterviewTime())
                .set(HrInterview::getLocation, entity.getLocation())
                .set(HrInterview::getStatus, entity.getStatus())
                .set(HrInterview::getScores, entity.getScores())
                .set(HrInterview::getComment, entity.getComment())
                .set(HrInterview::getRemark, entity.getRemark())
                .set(HrInterview::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrInterview> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrInterview::getId, ids)
                .eq(HrInterview::getDelFlag, NOT_DELETED)
                .set(HrInterview::getDelFlag, DELETED)
                .set(HrInterview::getUpdateBy, operator)
                .set(HrInterview::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrInterview> selectByCandidateId(Long candidateId) {
        if (candidateId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrInterview> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrInterview::getCandidateId, candidateId)
                .eq(HrInterview::getDelFlag, NOT_DELETED)
                .orderByAsc(HrInterview::getRound)
                .orderByAsc(HrInterview::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrInterview> buildWrapper(HrInterview condition) {
        LambdaQueryWrapper<HrInterview> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrInterview::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getCandidateId() != null, HrInterview::getCandidateId, condition.getCandidateId())
                .eq(condition.getPostingId() != null, HrInterview::getPostingId, condition.getPostingId())
                .eq(condition.getInterviewerId() != null, HrInterview::getInterviewerId, condition.getInterviewerId())
                .eq(condition.getRound() != null, HrInterview::getRound, condition.getRound())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrInterview::getStatus, condition.getStatus());
        return wrapper;
    }
}
