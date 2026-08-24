package org.flowengine.questionnaire.infrastructure.persistence.converter;

import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.*;
import org.flowengine.questionnaire.infrastructure.persistence.po.*;

/**
 * 问卷领域转换器
 */
public class QuestionnaireConverter {

    /**
     * PO -> Domain
     */
    public static Questionnaire toDomain(QuestionnairePO po) {
        if (po == null) return null;
        Questionnaire domain = new Questionnaire();
        // PO 的 id 是 String，AggregateRoot 使用 Long id
        if (po.getId() != null) {
            try {
                domain.setId(Long.parseLong(po.getId()));
            } catch (NumberFormatException e) {
                // 如果无法解析为 Long，保持 null
            }
        }
        domain.setTitle(po.getTitle());
        domain.setDescription(po.getDescription());
        domain.setCategoryId(po.getCategoryId());
        domain.setAccessFlag(po.getAccessFlag());
        domain.setAnonymousFlag(po.getAnonymousFlag());
        if (po.getStatus() != null) {
            domain.setStatus(QuestionnaireStatus.fromCode(po.getStatus()));
        }
        domain.setBeginTime(po.getBeginTime());
        domain.setEndTime(po.getEndTime());
        domain.setResponseCount(po.getResponseCount());
        domain.setTopFlag(po.getTopFlag());
        domain.setEliteFlag(po.getEliteFlag());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        return domain;
    }

    /**
     * Domain -> PO
     */
    public static QuestionnairePO toPO(Questionnaire domain) {
        if (domain == null) return null;
        QuestionnairePO po = new QuestionnairePO();
        if (domain.getId() != null) {
            po.setId(domain.getId().toString());
        }
        po.setTitle(domain.getTitle());
        po.setDescription(domain.getDescription());
        po.setCategoryId(domain.getCategoryId());
        po.setAccessFlag(domain.getAccessFlag());
        po.setAnonymousFlag(domain.getAnonymousFlag());
        if (domain.getStatus() != null) {
            po.setStatus(domain.getStatus().getCode());
        }
        po.setBeginTime(domain.getBeginTime());
        po.setEndTime(domain.getEndTime());
        po.setResponseCount(domain.getResponseCount());
        po.setTopFlag(domain.getTopFlag());
        po.setEliteFlag(domain.getEliteFlag());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        return po;
    }

    public static Question toDomain(QuestionPO po) {
        if (po == null) return null;
        Question domain = new Question();
        domain.setQuestionnaireId(po.getQuestionnaireId());
        domain.setContent(po.getContent());
        if (po.getType() != null) {
            domain.setQuestionType(QuestionType.fromCode(po.getType()));
        }
        domain.setRequired(po.getRequired());
        domain.setSortOrder(po.getSortOrder());
        domain.setMaxLength(po.getMaxLength());
        domain.setMinLength(po.getMinLength());
        domain.setMinScore(po.getMinScore());
        domain.setMaxScore(po.getMaxScore());
        return domain;
    }

    public static QuestionPO toPO(Question domain) {
        if (domain == null) return null;
        QuestionPO po = new QuestionPO();
        po.setQuestionnaireId(domain.getQuestionnaireId());
        po.setContent(domain.getContent());
        if (domain.getQuestionType() != null) {
            po.setType(domain.getQuestionType().getCode());
        }
        po.setRequired(domain.getRequired());
        po.setSortOrder(domain.getSortOrder());
        po.setMaxLength(domain.getMaxLength());
        po.setMinLength(domain.getMinLength());
        po.setMinScore(domain.getMinScore());
        po.setMaxScore(domain.getMaxScore());
        return po;
    }

    public static QuestionOption toDomain(QuestionOptionPO po) {
        if (po == null) return null;
        QuestionOption domain = new QuestionOption();
        domain.setQuestionId(po.getQuestionId());
        domain.setContent(po.getContent());
        domain.setValue(po.getValue());
        domain.setSortOrder(po.getSortOrder());
        domain.setIsDefault(po.getIsDefault());
        return domain;
    }

    public static QuestionOptionPO toPO(QuestionOption domain) {
        if (domain == null) return null;
        QuestionOptionPO po = new QuestionOptionPO();
        po.setQuestionId(domain.getQuestionId());
        po.setContent(domain.getContent());
        po.setValue(domain.getValue());
        po.setSortOrder(domain.getSortOrder());
        po.setIsDefault(domain.getIsDefault());
        return po;
    }

    public static QuestionnaireResponse toDomain(QuestionnaireResponsePO po) {
        if (po == null) return null;
        QuestionnaireResponse domain = new QuestionnaireResponse();
        domain.setQuestionnaireId(po.getQuestionnaireId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setAnonymous(po.getAnonymous());
        domain.setSubmitTime(po.getSubmitTime());
        domain.setIpAddress(po.getIpAddress());
        return domain;
    }

    public static QuestionnaireResponsePO toPO(QuestionnaireResponse domain) {
        if (domain == null) return null;
        QuestionnaireResponsePO po = new QuestionnaireResponsePO();
        po.setQuestionnaireId(domain.getQuestionnaireId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setAnonymous(domain.getAnonymous());
        po.setSubmitTime(domain.getSubmitTime());
        po.setIpAddress(domain.getIpAddress());
        return po;
    }

    public static ResponseAnswer toDomain(ResponseAnswerPO po) {
        if (po == null) return null;
        ResponseAnswer domain = new ResponseAnswer();
        domain.setResponseId(po.getResponseId());
        domain.setQuestionId(po.getQuestionId());
        if (po.getQuestionType() != null) {
            domain.setQuestionType(QuestionType.fromCode(po.getQuestionType()));
        }
        domain.setAnswerContent(po.getAnswerContent());
        return domain;
    }

    public static ResponseAnswerPO toPO(ResponseAnswer domain) {
        if (domain == null) return null;
        ResponseAnswerPO po = new ResponseAnswerPO();
        po.setResponseId(domain.getResponseId());
        po.setQuestionId(domain.getQuestionId());
        if (domain.getQuestionType() != null) {
            po.setQuestionType(domain.getQuestionType().getCode());
        }
        po.setAnswerContent(domain.getAnswerContent());
        return po;
    }
}