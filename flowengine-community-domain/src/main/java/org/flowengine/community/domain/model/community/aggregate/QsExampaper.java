package org.flowengine.community.domain.model.community.aggregate;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 试卷聚合根
 * <p>
 * 试卷是社区模块的聚合根，包含试卷的完整业务逻辑。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class QsExampaper {

    private Long id;
    private String title;
    private String description;
    private Integer totalScore;
    private Integer passScore;
    private Integer timeLimit;
    private Integer isShuffle;
    private Integer showAnswer;
    private Integer state;
    private Integer authAllUser;
    private String authUserIds;
    private Integer answerShowMode;
    private Integer seeAllScore;
    private String backgroundPhoto;
    private String remindMode;
    private Integer remindTime;
    private String scoreGrade;
    private Integer submitCount;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;

    public QsExampaper() {
    }

    public QsExampaper(Long id) {
        this.id = Objects.requireNonNull(id, "试卷ID不能为空");
    }

    public static QsExampaper create(String title, String description) {
        QsExampaper exampaper = new QsExampaper();
        exampaper.title = title;
        exampaper.description = description;
        exampaper.state = 1;
        exampaper.submitCount = 0;
        exampaper.isShuffle = 0;
        exampaper.showAnswer = 1;
        exampaper.authAllUser = 1;
        return exampaper;
    }

    public void publish() {
        this.state = 2;
    }

    public void start() {
        this.state = 3;
    }

    public void end() {
        this.state = 4;
    }

    public void incrementSubmit() {
        if (this.submitCount == null) {
            this.submitCount = 0;
        }
        this.submitCount++;
    }

    public boolean isPublished() {
        return this.state != null && this.state >= 2;
    }

    public boolean isEnded() {
        return this.state != null && this.state == 4;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getTotalScore() { return totalScore; }
    public void setTotalScore(Integer totalScore) { this.totalScore = totalScore; }
    public Integer getPassScore() { return passScore; }
    public void setPassScore(Integer passScore) { this.passScore = passScore; }
    public Integer getTimeLimit() { return timeLimit; }
    public void setTimeLimit(Integer timeLimit) { this.timeLimit = timeLimit; }
    public Integer getIsShuffle() { return isShuffle; }
    public void setIsShuffle(Integer isShuffle) { this.isShuffle = isShuffle; }
    public Integer getShowAnswer() { return showAnswer; }
    public void setShowAnswer(Integer showAnswer) { this.showAnswer = showAnswer; }
    public Integer getState() { return state; }
    public void setState(Integer state) { this.state = state; }
    public Integer getAuthAllUser() { return authAllUser; }
    public void setAuthAllUser(Integer authAllUser) { this.authAllUser = authAllUser; }
    public String getAuthUserIds() { return authUserIds; }
    public void setAuthUserIds(String authUserIds) { this.authUserIds = authUserIds; }
    public Integer getAnswerShowMode() { return answerShowMode; }
    public void setAnswerShowMode(Integer answerShowMode) { this.answerShowMode = answerShowMode; }
    public Integer getSeeAllScore() { return seeAllScore; }
    public void setSeeAllScore(Integer seeAllScore) { this.seeAllScore = seeAllScore; }
    public String getBackgroundPhoto() { return backgroundPhoto; }
    public void setBackgroundPhoto(String backgroundPhoto) { this.backgroundPhoto = backgroundPhoto; }
    public String getRemindMode() { return remindMode; }
    public void setRemindMode(String remindMode) { this.remindMode = remindMode; }
    public Integer getRemindTime() { return remindTime; }
    public void setRemindTime(Integer remindTime) { this.remindTime = remindTime; }
    public String getScoreGrade() { return scoreGrade; }
    public void setScoreGrade(String scoreGrade) { this.scoreGrade = scoreGrade; }
    public Integer getSubmitCount() { return submitCount; }
    public void setSubmitCount(Integer submitCount) { this.submitCount = submitCount; }
    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getUpdateBy() { return updateBy; }
    public void setUpdateBy(String updateBy) { this.updateBy = updateBy; }
    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }
    public String getDelFlag() { return delFlag; }
    public void setDelFlag(String delFlag) { this.delFlag = delFlag; }
    public String getTenantCode() { return tenantCode; }
    public void setTenantCode(String tenantCode) { this.tenantCode = tenantCode; }
}
