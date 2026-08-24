package org.flowengine.questionnaire.domain.model.questionnaire.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 问卷聚合根
 * <p>
 * 问卷是问卷调查系统的核心聚合根，管理问卷的整体信息和题目列表
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Getter
@Setter
public class Questionnaire extends AggregateRoot<Questionnaire> {

    /**
     * 问卷标题
     */
    private String title;

    /**
     * 问卷描述
     */
    private String description;

    /**
     * 问卷分类ID
     */
    private String categoryId;

    /**
     * 访问权限（1-所有人 2-指定人 3-仅创建人）
     */
    private String accessFlag;

    /**
     * 是否匿名（0-否 1-是）
     */
    private String anonymousFlag;

    /**
     * 问卷状态（0-草稿 1-已发布 2-已关闭）
     */
    private QuestionnaireStatus status;

    /**
     * 开始时间
     */
    private LocalDateTime beginTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 题目列表
     */
    private List<Question> questions = new ArrayList<>();

    /**
     * 已填写人数
     */
    private Integer responseCount;

    /**
     * 是否置顶
     */
    private Boolean topFlag;

    /**
     * 是否加精
     */
    private Boolean eliteFlag;

    public Questionnaire() {
        super();
        this.status = QuestionnaireStatus.DRAFT;
        this.responseCount = 0;
        this.topFlag = false;
        this.eliteFlag = false;
        this.anonymousFlag = "0";
    }

    public Questionnaire(String title, String description, String categoryId) {
        this();
        this.title = title;
        this.description = description;
        this.categoryId = categoryId;
    }

    /**
     * 发布问卷
     */
    public void publish(String operator) {
        if (this.status != QuestionnaireStatus.DRAFT && this.status != QuestionnaireStatus.CLOSED) {
            throw new IllegalStateException("只能发布草稿或已关闭的问卷");
        }
        this.status = QuestionnaireStatus.PUBLISHED;
        this.updateAggregate(operator);
    }

    /**
     * 关闭问卷
     */
    public void close(String operator) {
        if (this.status != QuestionnaireStatus.PUBLISHED) {
            throw new IllegalStateException("只能关闭已发布的问卷");
        }
        this.status = QuestionnaireStatus.CLOSED;
        this.updateAggregate(operator);
    }

    /**
     * 保存为草稿
     */
    public void saveAsDraft(String operator) {
        this.status = QuestionnaireStatus.DRAFT;
        this.updateAggregate(operator);
    }

    /**
     * 添加题目
     */
    public void addQuestion(Question question) {
        question.setSortOrder(questions.size() + 1);
        this.questions.add(question);
    }

    /**
     * 移除题目
     */
    public void removeQuestion(String questionId) {
        this.questions.removeIf(q -> questionId.equals(q.getEntityId()));
        reindexQuestions();
    }

    /**
     * 重新排序题目
     */
    private void reindexQuestions() {
        for (int i = 0; i < questions.size(); i++) {
            questions.get(i).setSortOrder(i + 1);
        }
    }

    /**
     * 增加响应计数
     */
    public void incrementResponseCount() {
        this.responseCount = (this.responseCount == null ? 0 : this.responseCount) + 1;
    }

    /**
     * 设置置顶
     */
    public void setTop(Boolean topFlag, String operator) {
        this.topFlag = topFlag;
        this.updateAggregate(operator);
    }

    /**
     * 设置加精
     */
    public void setElite(Boolean eliteFlag, String operator) {
        this.eliteFlag = eliteFlag;
        this.updateAggregate(operator);
    }

    /**
     * 判断问卷是否可填写
     */
    public boolean isFillable() {
        if (this.status != QuestionnaireStatus.PUBLISHED) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        if (this.beginTime != null && now.isBefore(this.beginTime)) {
            return false;
        }
        if (this.endTime != null && now.isAfter(this.endTime)) {
            return false;
        }
        return true;
    }

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<Questionnaire> getType() {
        return Questionnaire.class;
    }
}
