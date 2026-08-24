package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.QuestionnaireRepository;
import org.flowengine.community.domain.model.community.aggregate.Questionnaire;
import org.flowengine.community.infrastructure.community.mapper.QuestionnaireMapper;
import org.flowengine.community.infrastructure.community.persistence.QuestionnairePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 问卷仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class QuestionnaireRepositoryImpl implements QuestionnaireRepository {

    private final QuestionnaireMapper questionnaireMapper;

    @Override
    public Optional<Questionnaire> findById(Long id) {
        QuestionnairePO po = questionnaireMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Questionnaire> findList(String keyword, Integer state, String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return questionnaireMapper.selectQuestionnaireList(keyword, state, userId, offset, pageSize)
            .stream().map(this::mapToDomain).collect(Collectors.toList());
    }

    @Override
    public int count(String keyword, Integer state, String userId) {
        return questionnaireMapper.selectQuestionnaireCount(keyword, state, userId);
    }

    @Override
    public Questionnaire save(Questionnaire questionnaire) {
        QuestionnairePO po = toPO(questionnaire);
        if (questionnaire.getId() == null) {
            questionnaireMapper.insert(po);
        } else {
            questionnaireMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        questionnaireMapper.deleteQuestionnaire(id, null, LocalDateTime.now());
    }

    @Override
    public void updateState(Long id, String state) {
        questionnaireMapper.updateQuestionnaireState(id, state, null, LocalDateTime.now());
    }

    @Override
    public void incrementSubmittedCount(Long id) {
        questionnaireMapper.incrementSubmittedCount(id);
    }

    private Questionnaire toDomain(QuestionnairePO po) {
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setId(po.getId());
        questionnaire.setTitle(po.getTitle());
        questionnaire.setDescription(po.getDescription());
        questionnaire.setStartTime(po.getStartTime());
        questionnaire.setEndTime(po.getEndTime());
        questionnaire.setState(po.getState());
        questionnaire.setAnonymous(po.getAnonymous());
        questionnaire.setSubmittedCount(po.getSubmittedCount());
        questionnaire.setUserId(po.getUserId());
        questionnaire.setUserName(po.getUserName());
        questionnaire.setCreateBy(po.getCreateBy());
        questionnaire.setCreateTime(po.getCreateTime());
        questionnaire.setUpdateBy(po.getUpdateBy());
        questionnaire.setUpdateTime(po.getUpdateTime());
        questionnaire.setDelFlag(po.getDelFlag());
        return questionnaire;
    }

    private QuestionnairePO toPO(Questionnaire questionnaire) {
        QuestionnairePO po = new QuestionnairePO();
        po.setId(questionnaire.getId());
        po.setTitle(questionnaire.getTitle());
        po.setDescription(questionnaire.getDescription());
        po.setStartTime(questionnaire.getStartTime());
        po.setEndTime(questionnaire.getEndTime());
        po.setState(questionnaire.getState());
        po.setAnonymous(questionnaire.getAnonymous());
        po.setSubmittedCount(questionnaire.getSubmittedCount());
        po.setUserId(questionnaire.getUserId());
        po.setUserName(questionnaire.getUserName());
        po.setCreateBy(questionnaire.getCreateBy());
        po.setCreateTime(questionnaire.getCreateTime());
        po.setUpdateBy(questionnaire.getUpdateBy());
        po.setUpdateTime(questionnaire.getUpdateTime());
        po.setDelFlag(questionnaire.getDelFlag());
        return po;
    }

    private Questionnaire mapToDomain(java.util.Map<String, Object> map) {
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setId(Long.valueOf(String.valueOf(map.get("id"))));
        questionnaire.setTitle(String.valueOf(map.get("title")));
        questionnaire.setDescription(String.valueOf(map.get("description")));
        questionnaire.setState(String.valueOf(map.get("state")));
        questionnaire.setUserId(String.valueOf(map.get("userId")));
        questionnaire.setUserName(String.valueOf(map.get("userName")));
        return questionnaire;
    }
}
