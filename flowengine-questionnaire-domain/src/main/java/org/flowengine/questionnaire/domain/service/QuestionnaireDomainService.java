package org.flowengine.questionnaire.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.*;
import org.flowengine.questionnaire.domain.repository.QuestionnaireRepository;
import org.springframework.stereotype.Service;

/**
 * 问卷领域服务
 * <p>
 * 处理问卷相关业务逻辑，维护问卷和题目的关系
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionnaireDomainService {

    private final QuestionnaireRepository questionnaireRepository;

    /**
     * 创建问卷
     */
    public Questionnaire createQuestionnaire(String title, String description, String categoryId) {
        Questionnaire questionnaire = new Questionnaire(title, description, categoryId);
        questionnaireRepository.save(questionnaire);
        log.info("创建问卷成功: {}", questionnaire.getId());
        return questionnaire;
    }

    /**
     * 发布问卷
     */
    public void publishQuestionnaire(String questionnaireId, String operator) {
        Questionnaire questionnaire = questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在: " + questionnaireId));

        if (questionnaire.getQuestions().isEmpty()) {
            throw new IllegalStateException("问卷至少需要一道题目才能发布");
        }

        questionnaire.publish(operator);
        questionnaireRepository.save(questionnaire);
        log.info("发布问卷成功: {}", questionnaireId);
    }

    /**
     * 添加题目
     */
    public Question addQuestion(String questionnaireId, String content, QuestionType type, boolean required) {
        Questionnaire questionnaire = questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在: " + questionnaireId));

        if (questionnaire.getStatus() != QuestionnaireStatus.DRAFT) {
            throw new IllegalStateException("只有草稿状态的问卷可以添加题目");
        }

        Question question = new Question(content, type);
        question.setRequired(required);
        questionnaire.addQuestion(question);
        questionnaireRepository.save(questionnaire);

        log.info("添加题目成功: {} 到问卷: {}", question.getEntityId(), questionnaireId);
        return question;
    }

    /**
     * 关闭问卷
     */
    public void closeQuestionnaire(String questionnaireId, String operator) {
        Questionnaire questionnaire = questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在: " + questionnaireId));

        questionnaire.close(operator);
        questionnaireRepository.save(questionnaire);
        log.info("关闭问卷成功: {}", questionnaireId);
    }

    /**
     * 获取问卷完整信息（包含题目）
     */
    public Questionnaire getQuestionnaireWithQuestions(String questionnaireId) {
        return questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在: " + questionnaireId));
    }
}