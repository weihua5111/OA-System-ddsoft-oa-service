package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.QsQuestionRepository;
import org.flowengine.community.domain.model.community.aggregate.QsQuestion;
import org.flowengine.community.infrastructure.community.mapper.QsQuestionMapper;
import org.flowengine.community.infrastructure.community.persistence.QsQuestionPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 题库问题仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class QsQuestionRepositoryImpl implements QsQuestionRepository {

    private final QsQuestionMapper questionMapper;

    @Override
    public Optional<QsQuestion> findById(Long id) {
        QsQuestionPO po = questionMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Map<String, Object>> findList(String keyword, String columnId, String classId, String tag,
                                              String topFlag, String eliteFlag, int offset, int limit) {
        return questionMapper.selectQuestionList(keyword, columnId, classId, tag, topFlag, eliteFlag, offset, limit);
    }

    @Override
    public int count(String keyword, String columnId, String classId, String tag, String topFlag, String eliteFlag) {
        return questionMapper.selectQuestionListCount(keyword, columnId, classId, tag, topFlag, eliteFlag);
    }

    @Override
    public List<Map<String, Object>> findByUserId(String userId, int offset, int limit) {
        return questionMapper.selectByUserId(userId, offset, limit);
    }

    @Override
    public int countByUserId(String userId) {
        return questionMapper.selectCountByUserId(userId);
    }

    @Override
    public QsQuestion save(QsQuestion question) {
        QsQuestionPO po = toPO(question);
        if (question.getId() == null) {
            questionMapper.insert(po);
        } else {
            questionMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public int deleteById(Long id) {
        return questionMapper.deleteById(id);
    }

    @Override
    public int decrementAnswerCount(Long id) {
        questionMapper.decrementAnswerCount(id);
        return 1;
    }

    private QsQuestion toDomain(QsQuestionPO po) {
        if (po == null) return null;
        QsQuestion question = new QsQuestion();
        question.setId(po.getId());
        question.setUserId(po.getUserId());
        question.setTitle(po.getTitle());
        question.setComment(po.getComment());
        question.setTag(po.getTag());
        question.setAccessFlag(po.getAccessFlag());
        question.setColumnId(po.getColumnId());
        question.setClassId(po.getClassId());
        question.setTopFlag(po.getTopFlag());
        question.setTopDate(po.getTopDate());
        question.setTopBy(po.getTopBy());
        question.setEliteFlag(po.getEliteFlag());
        question.setEliteDate(po.getEliteDate());
        question.setEliteBy(po.getEliteBy());
        question.setCreateBy(po.getCreateBy());
        question.setCreateTime(po.getCreateTime());
        question.setUpdateBy(po.getUpdateBy());
        question.setUpdateTime(po.getUpdateTime());
        question.setDelFlag(po.getDelFlag());
        question.setTenantCode(po.getTenantCode());
        return question;
    }

    private QsQuestionPO toPO(QsQuestion question) {
        if (question == null) return null;
        QsQuestionPO po = new QsQuestionPO();
        po.setId(question.getId());
        po.setUserId(question.getUserId());
        po.setTitle(question.getTitle());
        po.setComment(question.getComment());
        po.setTag(question.getTag());
        po.setAccessFlag(question.getAccessFlag());
        po.setColumnId(question.getColumnId());
        po.setClassId(question.getClassId());
        po.setTopFlag(question.getTopFlag());
        po.setTopDate(question.getTopDate());
        po.setTopBy(question.getTopBy());
        po.setEliteFlag(question.getEliteFlag());
        po.setEliteDate(question.getEliteDate());
        po.setEliteBy(question.getEliteBy());
        po.setCreateBy(question.getCreateBy());
        po.setCreateTime(question.getCreateTime());
        po.setUpdateBy(question.getUpdateBy());
        po.setUpdateTime(question.getUpdateTime());
        po.setDelFlag(question.getDelFlag());
        po.setTenantCode(question.getTenantCode());
        return po;
    }
}