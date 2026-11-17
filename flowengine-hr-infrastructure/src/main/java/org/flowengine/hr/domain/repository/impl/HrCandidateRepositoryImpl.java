package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.infrastructure.hr.mapper.HrCandidateMapper;
import org.flowengine.infrastructure.hr.mapper.HrInterviewMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 候选人仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * tags 为 JSON 整块 text，整块读写不作查询过滤；
 * selectByPostingId 候选人表无 posting_id 列，借 HrInterviewMapper 两步查询
 * （均带 del_flag='0'，零裸 SQL，照 B2 selectByUserMonth 先例）。
 */
@RequiredArgsConstructor
@Repository
public class HrCandidateRepositoryImpl implements HrCandidateRepository {

    private final HrCandidateMapper mapper;

    /** 按职位查候选人跨表取 postingId→candidateIds 用（同域 Mapper 直借，不引入注解 SQL/XML） */
    private final HrInterviewMapper interviewMapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrCandidate selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrCandidate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCandidate::getId, id)
                .eq(HrCandidate::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrCandidate> selectPage(int pageNum, int pageSize, HrCandidate condition) {
        LambdaQueryWrapper<HrCandidate> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrCandidate::getCreateTime).orderByDesc(HrCandidate::getId);
        Page<HrCandidate> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrCandidate entity) {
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
    public int updateById(HrCandidate entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrCandidate> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrCandidate::getId, entity.getId())
                .eq(HrCandidate::getRevision, entity.getRevision())
                .eq(HrCandidate::getDelFlag, NOT_DELETED)
                .set(HrCandidate::getRevision, entity.getRevision() + 1)
                .set(HrCandidate::getUpdateTime, LocalDateTime.now())
                .set(HrCandidate::getName, entity.getName())
                .set(HrCandidate::getPhone, entity.getPhone())
                .set(HrCandidate::getEmail, entity.getEmail())
                .set(HrCandidate::getChannel, entity.getChannel())
                .set(HrCandidate::getTags, entity.getTags())
                .set(HrCandidate::getResumeUrl, entity.getResumeUrl())
                .set(HrCandidate::getBlacklistHit, entity.getBlacklistHit())
                .set(HrCandidate::getTalentId, entity.getTalentId())
                .set(HrCandidate::getRemark, entity.getRemark())
                .set(HrCandidate::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrCandidate> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrCandidate::getId, ids)
                .eq(HrCandidate::getDelFlag, NOT_DELETED)
                .set(HrCandidate::getDelFlag, DELETED)
                .set(HrCandidate::getUpdateBy, operator)
                .set(HrCandidate::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrCandidate> selectByPostingId(Long postingId) {
        if (postingId == null) {
            return List.of();
        }
        // 第一步：按职位取未删除面试记录的候选人 id（候选人表无 posting_id 列，跨表条件拆两步，零裸 SQL）
        LambdaQueryWrapper<HrInterview> interviewWrapper = new LambdaQueryWrapper<>();
        interviewWrapper.select(HrInterview::getCandidateId)
                .eq(HrInterview::getPostingId, postingId)
                .eq(HrInterview::getDelFlag, NOT_DELETED);
        List<Long> candidateIds = interviewMapper.selectList(interviewWrapper).stream()
                .map(HrInterview::getCandidateId).distinct().toList();
        if (candidateIds.isEmpty()) {
            return List.of();
        }
        // 第二步：候选人 IN candidateIds（一人多轮面试 distinct 去重防重复行）
        LambdaQueryWrapper<HrCandidate> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(HrCandidate::getId, candidateIds)
                .eq(HrCandidate::getDelFlag, NOT_DELETED)
                .orderByDesc(HrCandidate::getCreateTime)
                .orderByDesc(HrCandidate::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrCandidate> buildWrapper(HrCandidate condition) {
        LambdaQueryWrapper<HrCandidate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCandidate::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getName()), HrCandidate::getName, condition.getName())
                .eq(StringUtils.isNotBlank(condition.getPhone()), HrCandidate::getPhone, condition.getPhone())
                .eq(StringUtils.isNotBlank(condition.getChannel()), HrCandidate::getChannel, condition.getChannel())
                .eq(condition.getBlacklistHit() != null, HrCandidate::getBlacklistHit, condition.getBlacklistHit())
                .eq(condition.getTalentId() != null, HrCandidate::getTalentId, condition.getTalentId());
        return wrapper;
    }
}
