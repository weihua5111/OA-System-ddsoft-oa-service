package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;
import org.flowengine.answer.domain.repository.AnswerRepository;
import org.flowengine.answer.infrastructure.mapper.QaAnswerMapper;
import org.flowengine.answer.infrastructure.persistence.QaAnswerPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 回答仓储实现。
 * 20261126-chenweihua：clearAccepted/markAccepted 配对支撑「采纳更换」（先清旧再立新，
 * 同事务由应用层保证）；详情页分页按 is_accepted DESC, like_count DESC, create_time ASC
 * （采纳置顶，char(1) '1' &gt; '0' 字典序即采纳在前）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class AnswerRepositoryImpl implements AnswerRepository {

    private final QaAnswerMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public QaAnswer selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<QaAnswerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaAnswerPO::getId, id)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(QaAnswer a) {
        QaAnswerPO po = toPO(a);
        int rows = mapper.insert(po);
        a.setId(po.getId());
        return rows;
    }

    @Override
    public int updateContent(QaAnswer a) {
        LambdaUpdateWrapper<QaAnswerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaAnswerPO::getId, a.getId())
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .set(QaAnswerPO::getContent, a.getContent())
                .set(QaAnswerPO::getContentText, a.getContentText())
                .set(QaAnswerPO::getAttachments, a.getAttachments())
                .set(QaAnswerPO::getUpdateBy, a.getUpdateBy())
                .set(QaAnswerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public long countByQuestionAndAuthor(Long questionId, Long authorId) {
        LambdaQueryWrapper<QaAnswerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaAnswerPO::getQuestionId, questionId)
                .eq(QaAnswerPO::getAuthorId, authorId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED);
        Long total = mapper.selectCount(wrapper);
        return total == null ? 0L : total;
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<QaAnswerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaAnswerPO::getId, id)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .set(QaAnswerPO::getDelFlag, DELETED)
                .set(QaAnswerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteByQuestionId(Long questionId) {
        LambdaUpdateWrapper<QaAnswerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaAnswerPO::getQuestionId, questionId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .set(QaAnswerPO::getDelFlag, DELETED)
                .set(QaAnswerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int clearAccepted(Long questionId) {
        LambdaUpdateWrapper<QaAnswerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaAnswerPO::getQuestionId, questionId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .set(QaAnswerPO::getIsAccepted, "0")
                .set(QaAnswerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int markAccepted(Long answerId) {
        LambdaUpdateWrapper<QaAnswerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaAnswerPO::getId, answerId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .set(QaAnswerPO::getIsAccepted, "1")
                .set(QaAnswerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int incrLikeCount(Long id, int delta) {
        LambdaUpdateWrapper<QaAnswerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaAnswerPO::getId, id)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .setSql("like_count = like_count + {0}", delta);
        return mapper.update(null, wrapper);
    }

    @Override
    public PageResult<QaAnswer> pageByQuestion(Long questionId, int pageNum, int pageSize) {
        LambdaQueryWrapper<QaAnswerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaAnswerPO::getQuestionId, questionId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .orderByDesc(QaAnswerPO::getIsAccepted)
                .orderByDesc(QaAnswerPO::getLikeCount)
                .orderByAsc(QaAnswerPO::getCreateTime);
        Page<QaAnswerPO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public PageResult<QaAnswer> pageByAuthor(Long authorId, int pageNum, int pageSize) {
        LambdaQueryWrapper<QaAnswerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaAnswerPO::getAuthorId, authorId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .orderByDesc(QaAnswerPO::getCreateTime);
        Page<QaAnswerPO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<QaAnswer> selectByQuestionId(Long questionId) {
        LambdaQueryWrapper<QaAnswerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaAnswerPO::getQuestionId, questionId)
                .eq(QaAnswerPO::getDelFlag, NOT_DELETED)
                .orderByAsc(QaAnswerPO::getCreateTime);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    private QaAnswer toDomain(QaAnswerPO po) {
        if (po == null) {
            return null;
        }
        QaAnswer a = new QaAnswer();
        a.setId(po.getId());
        a.setQuestionId(po.getQuestionId());
        a.setContent(po.getContent());
        a.setContentText(po.getContentText());
        a.setAuthorId(po.getAuthorId());
        a.setLikeCount(po.getLikeCount());
        a.setIsAccepted(po.getIsAccepted());
        a.setAttachments(po.getAttachments());
        a.setTenantId(po.getTenantId());
        a.setDelFlag(po.getDelFlag());
        a.setCreateBy(po.getCreateBy());
        a.setCreateTime(po.getCreateTime());
        a.setUpdateBy(po.getUpdateBy());
        a.setUpdateTime(po.getUpdateTime());
        return a;
    }

    private QaAnswerPO toPO(QaAnswer a) {
        QaAnswerPO po = new QaAnswerPO();
        po.setId(a.getId());
        po.setQuestionId(a.getQuestionId());
        po.setContent(a.getContent());
        po.setContentText(a.getContentText());
        po.setAuthorId(a.getAuthorId());
        po.setLikeCount(a.getLikeCount());
        po.setIsAccepted(a.getIsAccepted());
        po.setAttachments(a.getAttachments());
        po.setTenantId(a.getTenantId());
        po.setDelFlag(a.getDelFlag());
        po.setCreateBy(a.getCreateBy());
        po.setCreateTime(a.getCreateTime());
        po.setUpdateBy(a.getUpdateBy());
        po.setUpdateTime(a.getUpdateTime());
        return po;
    }
}
