package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityQuestionnaireRepository;
import org.flowengine.community.domain.model.community.aggregate.Questionnaire;
import org.flowengine.community.domain.model.community.aggregate.QuestionnaireAnswer;
import org.flowengine.community.domain.model.community.aggregate.QuestionnaireOption;
import org.flowengine.community.domain.model.community.aggregate.QuestionnaireQuestion;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireAnswerPO;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireOptionPO;
import org.flowengine.community.infrastructure.community.persistence.QuestionnaireQuestionPO;
import org.flowengine.community.infrastructure.community.mapper.QuestionnaireAnswerMapper;
import org.flowengine.community.infrastructure.community.mapper.QuestionnaireMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityQuestionnaireRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class CommunityQuestionnaireRepositoryImpl implements CommunityQuestionnaireRepository {

    private final org.flowengine.community.infrastructure.community.mapper.QuestionnaireMapper questionnaireMapper;
    private final org.flowengine.community.infrastructure.community.mapper.QuestionnaireAnswerMapper questionnaireAnswerMapper;

    @Override
    public List<Map<String, Object>> selectQuestionnaireList(String keyword, Integer state, String userId, int offset, int limit) {
        return questionnaireMapper.selectQuestionnaireList(keyword, state, userId, offset, limit);
    }

    @Override
    public int selectQuestionnaireCount(Integer state) {
        return questionnaireMapper.selectQuestionnaireCount(state);
    }

    @Override
    public int selectQuestionnaireCount(String keyword, Integer state, String userId) {
        return questionnaireMapper.selectQuestionnaireCount(keyword, state, userId);
    }

    @Override
    public Map<String, Object> selectQuestionnaireDetail(Long id) {
        return questionnaireMapper.selectQuestionnaireDetail(id);
    }

    @Override
    public List<Map<String, Object>> selectQuestionnaireQuestions(Long questionnaireId) {
        return questionnaireMapper.selectQuestionnaireQuestions(questionnaireId);
    }

    @Override
    public List<Map<String, Object>> selectQuestionOptions(Long questionnaireId) {
        return questionnaireMapper.selectQuestionOptions(questionnaireId);
    }

    @Override
    public int updateQuestionnaireState(Long id, String state, String updateBy, LocalDateTime updateTime) {
        return questionnaireMapper.updateQuestionnaireState(id, state, updateBy, updateTime);
    }

    @Override
    public int incrementSubmittedCount(Long id) {
        return questionnaireMapper.incrementSubmittedCount(id);
    }

    @Override
    public int deleteQuestionnaire(Long id, String updateBy, LocalDateTime updateTime) {
        return questionnaireMapper.deleteQuestionnaire(id, updateBy, updateTime);
    }

    @Override
    public int batchDeleteQuestionnaires(List<Long> ids, String updateBy, LocalDateTime updateTime) {
        return questionnaireMapper.batchDeleteQuestionnaires(ids, updateBy, updateTime);
    }

    @Override
    public int deleteQuestionsByQuestionnaireId(Long questionnaireId) {
        return questionnaireMapper.deleteQuestionsByQuestionnaireId(questionnaireId);
    }

    @Override
    public int deleteOptionsByQuestionnaireId(Long questionnaireId) {
        return questionnaireMapper.deleteOptionsByQuestionnaireId(questionnaireId);
    }

    @Override
    public int insertQuestion(QuestionnaireQuestion question) {
        return questionnaireMapper.insertQuestion(BeanUtil.copyProperties(question, QuestionnaireQuestionPO.class));
    }

    @Override
    public int insertOption(QuestionnaireOption option) {
        return questionnaireMapper.insertOption(BeanUtil.copyProperties(option, QuestionnaireOptionPO.class));
    }

    @Override
    public int batchInsertAnswers(List<QuestionnaireAnswer> answers) {
        return questionnaireAnswerMapper.batchInsertAnswers(answers.stream()
                .map(x -> BeanUtil.<QuestionnaireAnswerPO>copyProperties(x, QuestionnaireAnswerPO.class))
                .toList());
    }

    @Override
    public List<Map<String, Object>> selectAnswersByUserAndQuestionnaire(Long questionnaireId, String userId) {
        return questionnaireAnswerMapper.selectAnswersByUserAndQuestionnaire(questionnaireId, userId);
    }

    @Override
    public List<Map<String, Object>> selectAnswerStatisticsByQuestion(Long questionId) {
        return questionnaireAnswerMapper.selectAnswerStatisticsByQuestion(questionId);
    }

    @Override
    public int countDistinctParticipants(Long questionnaireId) {
        return questionnaireAnswerMapper.countDistinctParticipants(questionnaireId);
    }

    @Override
    public int checkUserSubmitted(Long questionnaireId, String userId) {
        return questionnaireAnswerMapper.checkUserSubmitted(questionnaireId, userId);
    }

    @Override
    public int deleteUserAnswers(Long questionnaireId, String userId, LocalDateTime updateTime) {
        return questionnaireAnswerMapper.deleteUserAnswers(questionnaireId, userId, updateTime);
    }

    @Override
    public int deleteByQuestionnaireId(Long questionnaireId) {
        return questionnaireAnswerMapper.deleteByQuestionnaireId(questionnaireId);
    }

    @Override
    public List<Map<String, Object>> selectParticipatedQuestionnaireIds(String userId) {
        return questionnaireAnswerMapper.selectParticipatedQuestionnaireIds(userId);
    }

    @Override
    public List<Map<String, Object>> selectOptionsByQuestionId(Long questionId) {
        return questionnaireAnswerMapper.selectOptionsByQuestionId(questionId);
    }

    @Override
    public List<Map<String, Object>> selectParticipants(Long questionnaireId, int offset, int limit) {
        return questionnaireAnswerMapper.selectParticipants(questionnaireId, offset, limit);
    }

    @Override
    public int countDistinctParticipantsByUser(String userId) {
        return questionnaireAnswerMapper.countDistinctParticipantsByUser(userId);
    }

    // ===== 实体级通用持久化能力实现 =====
    @Override
    public int insertQuestionnaire(Questionnaire entity) {
        return questionnaireMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.QuestionnairePO.class));
    }

    @Override
    public Questionnaire selectQuestionnaireById(Long id) {
        return BeanUtil.copyProperties(questionnaireMapper.selectById(id), Questionnaire.class);
    }

    @Override
    public int updateQuestionnaireById(Questionnaire entity) {
        return questionnaireMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.QuestionnairePO.class));
    }

}
