package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaCollect;
import org.flowengine.answer.domain.repository.CollectRepository;
import org.flowengine.answer.infrastructure.mapper.QaCollectMapper;
import org.flowengine.answer.infrastructure.persistence.QaCollectPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 收藏仓储实现。
 * 20261126-chenweihua：(user_id, question_id) 局部唯一防重复收藏；
 * selectCollectedQuestionIds 一次 IN 查回本页已收藏集合，列表页组装 collected 标记禁 N+1（Task 6 消费）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class CollectRepositoryImpl implements CollectRepository {

    private final QaCollectMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public boolean exists(Long userId, Long questionId) {
        LambdaQueryWrapper<QaCollectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCollectPO::getUserId, userId)
                .eq(QaCollectPO::getQuestionId, questionId)
                .eq(QaCollectPO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    @Override
    public boolean insertIfAbsent(QaCollect c) {
        QaCollectPO po = toPO(c);
        po.setId(IdWorker.getId());
        int rows = mapper.insertIgnore(po);
        if (rows == 1) {
            c.setId(po.getId());
        }
        return rows == 1;
    }

    @Override
    public int softDelete(Long userId, Long questionId) {
        LambdaUpdateWrapper<QaCollectPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaCollectPO::getUserId, userId)
                .eq(QaCollectPO::getQuestionId, questionId)
                .eq(QaCollectPO::getDelFlag, NOT_DELETED)
                .set(QaCollectPO::getDelFlag, DELETED)
                .set(QaCollectPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public PageResult<QaCollect> pageByUser(Long userId, int pageNum, int pageSize) {
        LambdaQueryWrapper<QaCollectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCollectPO::getUserId, userId)
                .eq(QaCollectPO::getDelFlag, NOT_DELETED)
                .orderByDesc(QaCollectPO::getCreateTime);
        Page<QaCollectPO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public int softDeleteByQuestionId(Long questionId) {
        LambdaUpdateWrapper<QaCollectPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaCollectPO::getQuestionId, questionId)
                .eq(QaCollectPO::getDelFlag, NOT_DELETED)
                .set(QaCollectPO::getDelFlag, DELETED)
                .set(QaCollectPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public Set<Long> selectCollectedQuestionIds(Long userId, List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return Set.of();
        }
        LambdaQueryWrapper<QaCollectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(QaCollectPO::getQuestionId)
                .eq(QaCollectPO::getUserId, userId)
                .in(QaCollectPO::getQuestionId, questionIds)
                .eq(QaCollectPO::getDelFlag, NOT_DELETED);
        return mapper.selectObjs(wrapper).stream()
                .filter(Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .collect(Collectors.toSet());
    }

    private QaCollect toDomain(QaCollectPO po) {
        if (po == null) {
            return null;
        }
        QaCollect c = new QaCollect();
        c.setId(po.getId());
        c.setUserId(po.getUserId());
        c.setQuestionId(po.getQuestionId());
        c.setTenantId(po.getTenantId());
        c.setDelFlag(po.getDelFlag());
        c.setCreateBy(po.getCreateBy());
        c.setCreateTime(po.getCreateTime());
        c.setUpdateBy(po.getUpdateBy());
        c.setUpdateTime(po.getUpdateTime());
        return c;
    }

    private QaCollectPO toPO(QaCollect c) {
        QaCollectPO po = new QaCollectPO();
        po.setId(c.getId());
        po.setUserId(c.getUserId());
        po.setQuestionId(c.getQuestionId());
        po.setTenantId(c.getTenantId());
        po.setDelFlag(c.getDelFlag());
        po.setCreateBy(c.getCreateBy());
        po.setCreateTime(c.getCreateTime());
        po.setUpdateBy(c.getUpdateBy());
        po.setUpdateTime(c.getUpdateTime());
        return po;
    }
}
