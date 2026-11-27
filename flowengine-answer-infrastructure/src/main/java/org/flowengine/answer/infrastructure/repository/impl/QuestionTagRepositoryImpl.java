package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.entity.QaQuestionTag;
import org.flowengine.answer.domain.repository.QuestionTagRepository;
import org.flowengine.answer.infrastructure.mapper.QaQuestionTagMapper;
import org.flowengine.answer.infrastructure.persistence.QaQuestionTagPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 问题-标签关联仓储实现。
 * 20261126-chenweihua：编辑问题先 softDeleteByQuestionId 再 insertBatch 全量重建
 * （≤5 个标签，逐条 insert 代价可忽略）；selectByQuestionIds 一次 IN 查回本页全部关联，禁 N+1。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class QuestionTagRepositoryImpl implements QuestionTagRepository {

    private final QaQuestionTagMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public int insertBatch(Long questionId, List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) {
            return 0;
        }
        int rows = 0;
        for (Long tagId : tagIds) {
            QaQuestionTagPO po = new QaQuestionTagPO();
            po.setId(IdWorker.getId());
            po.setQuestionId(questionId);
            po.setTagId(tagId);
            po.setDelFlag(NOT_DELETED);
            po.setCreateTime(LocalDateTime.now());
            rows += mapper.insertIgnore(po);
        }
        return rows;
    }

    @Override
    public int softDeleteByQuestionId(Long questionId) {
        LambdaUpdateWrapper<QaQuestionTagPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaQuestionTagPO::getQuestionId, questionId)
                .eq(QaQuestionTagPO::getDelFlag, NOT_DELETED)
                .set(QaQuestionTagPO::getDelFlag, DELETED)
                .set(QaQuestionTagPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<Long> selectTagIdsByQuestionId(Long questionId) {
        LambdaQueryWrapper<QaQuestionTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(QaQuestionTagPO::getTagId)
                .eq(QaQuestionTagPO::getQuestionId, questionId)
                .eq(QaQuestionTagPO::getDelFlag, NOT_DELETED);
        return mapper.selectObjs(wrapper).stream()
                .filter(Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .toList();
    }

    @Override
    public List<QaQuestionTag> selectByQuestionIds(List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<QaQuestionTagPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(QaQuestionTagPO::getQuestionId, questionIds)
                .eq(QaQuestionTagPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    private QaQuestionTag toDomain(QaQuestionTagPO po) {
        if (po == null) {
            return null;
        }
        QaQuestionTag qt = new QaQuestionTag();
        qt.setId(po.getId());
        qt.setQuestionId(po.getQuestionId());
        qt.setTagId(po.getTagId());
        qt.setTenantId(po.getTenantId());
        qt.setDelFlag(po.getDelFlag());
        qt.setCreateBy(po.getCreateBy());
        qt.setCreateTime(po.getCreateTime());
        qt.setUpdateBy(po.getUpdateBy());
        qt.setUpdateTime(po.getUpdateTime());
        return qt;
    }
}
