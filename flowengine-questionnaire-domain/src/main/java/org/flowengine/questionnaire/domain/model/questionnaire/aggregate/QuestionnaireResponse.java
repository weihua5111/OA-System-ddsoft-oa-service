package org.flowengine.questionnaire.domain.model.questionnaire.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 问卷响应聚合根
 * <p>
 * 管理用户对问卷的填写记录
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class QuestionnaireResponse extends AggregateRoot<QuestionnaireResponse> {

    /**
     * 问卷ID
     */
    private String questionnaireId;

    /**
     * 填写人用户ID
     */
    private String userId;

    /**
     * 填写人姓名
     */
    private String userName;

    /**
     * 是否匿名提交
     */
    private Boolean anonymous;

    /**
     * 提交时间
     */
    private LocalDateTime submitTime;

    /**
     * IP地址
     */
    private String ipAddress;

    /**
     * 答题记录列表
     */
    private List<ResponseAnswer> answers = new ArrayList<>();

    public QuestionnaireResponse() {
        super();
        this.submitTime = LocalDateTime.now();
        this.anonymous = false;
    }

    public QuestionnaireResponse(String questionnaireId, String userId, Boolean anonymous) {
        this();
        this.questionnaireId = questionnaireId;
        this.userId = userId;
        this.anonymous = anonymous;
    }

    /**
     * 添加答题记录
     */
    public void addAnswer(ResponseAnswer answer) {
        this.answers.add(answer);
    }

    /**
     * 提交响应
     */
    public void submit(String operator) {
        this.submitTime = LocalDateTime.now();
        this.updateAggregate(operator);
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<QuestionnaireResponse> getType() {
        return QuestionnaireResponse.class;
    }
}
