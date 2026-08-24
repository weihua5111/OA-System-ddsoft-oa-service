package org.flowengine.questionnaire.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.*;
import org.flowengine.questionnaire.domain.repository.QuestionnaireRepository;
import org.flowengine.questionnaire.domain.repository.QuestionnaireResponseRepository;
import org.springframework.stereotype.Service;

/**
 * 问卷响应领域服务
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionnaireResponseDomainService {

    private final QuestionnaireRepository questionnaireRepository;
    private final QuestionnaireResponseRepository responseRepository;

    /**
     * 提交问卷响应
     */
    public QuestionnaireResponse submitResponse(String questionnaireId, String userId, boolean anonymous) {
        Questionnaire questionnaire = questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在: " + questionnaireId));

        if (!questionnaire.isFillable()) {
            throw new IllegalStateException("问卷当前不可填写");
        }

        if (!anonymous && responseRepository.existsByQuestionnaireIdAndUserId(questionnaireId, userId)) {
            throw new IllegalStateException("您已经提交过该问卷");
        }

        QuestionnaireResponse response = new QuestionnaireResponse(questionnaireId, userId, anonymous);
        responseRepository.save(response);

        questionnaire.incrementResponseCount();
        questionnaireRepository.save(questionnaire);

        log.info("提交问卷响应成功: {} 用户: {}", response.getId(), anonymous ? "匿名" : userId);
        return response;
    }

    /**
     * 获取问卷响应统计
     */
    public ResponseStatistics getResponseStatistics(String questionnaireId) {
        Long responseCount = responseRepository.countByQuestionnaireId(questionnaireId);
        return new ResponseStatistics(responseCount);
    }

    /**
     * 内部类：响应统计
     */
    public record ResponseStatistics(Long totalResponses) {}
}