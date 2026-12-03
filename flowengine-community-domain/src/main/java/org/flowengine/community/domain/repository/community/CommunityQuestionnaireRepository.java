package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Questionnaire;
import org.flowengine.community.domain.model.community.aggregate.QuestionnaireAnswer;
import org.flowengine.community.domain.model.community.aggregate.QuestionnaireOption;
import org.flowengine.community.domain.model.community.aggregate.QuestionnaireQuestion;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityQuestionnaireRepository（domain 端口）。 */
public interface CommunityQuestionnaireRepository {

    List<Map<String, Object>> selectQuestionnaireList(String keyword, Integer state, String userId, int offset, int limit);
    int selectQuestionnaireCount(Integer state);
    int selectQuestionnaireCount(String keyword, Integer state, String userId);
    Map<String, Object> selectQuestionnaireDetail(Long id);
    List<Map<String, Object>> selectQuestionnaireQuestions(Long questionnaireId);
    List<Map<String, Object>> selectQuestionOptions(Long questionnaireId);
    int updateQuestionnaireState(Long id, String state, String updateBy, LocalDateTime updateTime);
    int incrementSubmittedCount(Long id);
    int deleteQuestionnaire(Long id, String updateBy, LocalDateTime updateTime);
    int batchDeleteQuestionnaires(List<Long> ids, String updateBy, LocalDateTime updateTime);
    int deleteQuestionsByQuestionnaireId(Long questionnaireId);
    int deleteOptionsByQuestionnaireId(Long questionnaireId);
    int insertQuestion(QuestionnaireQuestion question);
    int insertOption(QuestionnaireOption option);
    int batchInsertAnswers(List<QuestionnaireAnswer> answers);
    List<Map<String, Object>> selectAnswersByUserAndQuestionnaire(Long questionnaireId, String userId);
    List<Map<String, Object>> selectAnswerStatisticsByQuestion(Long questionId);
    int countDistinctParticipants(Long questionnaireId);
    int checkUserSubmitted(Long questionnaireId, String userId);
    int deleteUserAnswers(Long questionnaireId, String userId, LocalDateTime updateTime);
    int deleteByQuestionnaireId(Long questionnaireId);
    List<Map<String, Object>> selectParticipatedQuestionnaireIds(String userId);
    List<Map<String, Object>> selectOptionsByQuestionId(Long questionId);
    List<Map<String, Object>> selectParticipants(Long questionnaireId, int offset, int limit);
    int countDistinctParticipantsByUser(String userId);

    // ===== 实体级通用持久化能力（由 infrastructure 适配器实现） =====
    int insertQuestionnaire(Questionnaire entity);
    Questionnaire selectQuestionnaireById(Long id);
    int updateQuestionnaireById(Questionnaire entity);
}
