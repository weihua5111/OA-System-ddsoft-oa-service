package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaComment;
import org.flowengine.answer.domain.enums.TargetType;
import org.flowengine.answer.domain.repository.CommentRepository;
import org.flowengine.answer.infrastructure.mapper.QaAnswerMapper;
import org.flowengine.answer.infrastructure.mapper.QaCommentMapper;
import org.flowengine.answer.infrastructure.persistence.QaAnswerPO;
import org.flowengine.answer.infrastructure.persistence.QaCommentPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 评论仓储实现。
 * 20261126-chenweihua：softDeleteByQuestionId 先查该问题全部回答 ids（注入 AnswerMapper 直查——
 * 仓储实现同层可互注入 Mapper，比绕 AnswerRepository 转实体更简），再一条 UPDATE 软删
 * 「question 目标 + answer 目标 IN ids」两组评论；OR 用 and(w -&gt; ...) 收组，
 * 防 OR 扩散到 del_flag 守卫上（MyBatis-Plus 条件构造最常见的坑）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository("answerCommentRepositoryImpl")
public class CommentRepositoryImpl implements CommentRepository {

    private final QaCommentMapper mapper;

    private final QaAnswerMapper answerMapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public int insert(QaComment c) {
        QaCommentPO po = toPO(c);
        int rows = mapper.insert(po);
        c.setId(po.getId());
        return rows;
    }

    @Override
    public List<QaComment> selectByIds(List<Long> ids) {
        // 20261126-chenweihua：Task 8 pageComments 批量回查被回复评论（照 QuestionRepositoryImpl 同名口径）
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<QaCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(QaCommentPO::getId, ids)
                .eq(QaCommentPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<QaCommentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaCommentPO::getId, id)
                .eq(QaCommentPO::getDelFlag, NOT_DELETED)
                .set(QaCommentPO::getDelFlag, DELETED)
                .set(QaCommentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteByTarget(String targetType, Long targetId) {
        LambdaUpdateWrapper<QaCommentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaCommentPO::getTargetType, targetType)
                .eq(QaCommentPO::getTargetId, targetId)
                .eq(QaCommentPO::getDelFlag, NOT_DELETED)
                .set(QaCommentPO::getDelFlag, DELETED)
                .set(QaCommentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteByQuestionId(Long questionId) {
        // 先直查该问题未删除回答的 ids（只 select id 列，不拉内容大字段）
        LambdaQueryWrapper<QaAnswerPO> answerQuery = new LambdaQueryWrapper<>();
        answerQuery.select(QaAnswerPO::getId)
                .eq(QaAnswerPO::getQuestionId, questionId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED);
        List<Long> answerIds = answerMapper.selectObjs(answerQuery).stream()
                .filter(Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .toList();

        LambdaUpdateWrapper<QaCommentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaCommentPO::getDelFlag, NOT_DELETED)
                .and(w -> {
                    w.nested(x -> x.eq(QaCommentPO::getTargetType, TargetType.QUESTION.getCode())
                            .eq(QaCommentPO::getTargetId, questionId));
                    if (!answerIds.isEmpty()) {
                        w.or(x -> x.eq(QaCommentPO::getTargetType, TargetType.ANSWER.getCode())
                                .in(QaCommentPO::getTargetId, answerIds));
                    }
                })
                .set(QaCommentPO::getDelFlag, DELETED)
                .set(QaCommentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public PageResult<QaComment> pageByTarget(String targetType, Long targetId, int pageNum, int pageSize) {
        LambdaQueryWrapper<QaCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCommentPO::getTargetType, targetType)
                .eq(QaCommentPO::getTargetId, targetId)
                .eq(QaCommentPO::getDelFlag, NOT_DELETED)
                .orderByAsc(QaCommentPO::getCreateTime);
        Page<QaCommentPO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public QaComment selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<QaCommentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaCommentPO::getId, id)
                .eq(QaCommentPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    private QaComment toDomain(QaCommentPO po) {
        if (po == null) {
            return null;
        }
        QaComment c = new QaComment();
        c.setId(po.getId());
        c.setTargetType(po.getTargetType());
        c.setTargetId(po.getTargetId());
        c.setContent(po.getContent());
        c.setAuthorId(po.getAuthorId());
        c.setReplyToId(po.getReplyToId());
        c.setTenantId(po.getTenantId());
        c.setDelFlag(po.getDelFlag());
        c.setCreateBy(po.getCreateBy());
        c.setCreateTime(po.getCreateTime());
        c.setUpdateBy(po.getUpdateBy());
        c.setUpdateTime(po.getUpdateTime());
        return c;
    }

    private QaCommentPO toPO(QaComment c) {
        QaCommentPO po = new QaCommentPO();
        po.setId(c.getId());
        po.setTargetType(c.getTargetType());
        po.setTargetId(c.getTargetId());
        po.setContent(c.getContent());
        po.setAuthorId(c.getAuthorId());
        po.setReplyToId(c.getReplyToId());
        po.setTenantId(c.getTenantId());
        po.setDelFlag(c.getDelFlag());
        po.setCreateBy(c.getCreateBy());
        po.setCreateTime(c.getCreateTime());
        po.setUpdateBy(c.getUpdateBy());
        po.setUpdateTime(c.getUpdateTime());
        return po;
    }
}
