package org.flowengine.community.domain.model.testpaper.aggregate;

import java.time.LocalDateTime;

/**
 * 试卷模板聚合根
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TestpaperTemplate {

    private Long id;
    private String name;
    private String code;
    private Integer type;
    private String description;
    private Integer totalScore;
    private Integer passScore;
    private Integer timeLimit;
    private String questionStructure;
    private Integer status;
    private Integer isShuffle;
    private Integer showAnswer;
    private LocalDateTime publishTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    public TestpaperTemplate() {
    }

    public TestpaperTemplate(Long id) {
        this.id = id;
    }

    public static TestpaperTemplate create(String name, String code, Integer type) {
        TestpaperTemplate template = new TestpaperTemplate();
        template.name = name;
        template.code = code;
        template.type = type;
        template.status = 1;
        return template;
    }

    public void publish(String updateBy) {
        this.status = 2;
        this.publishTime = LocalDateTime.now();
        this.updateBy = updateBy;
    }

    public void unpublish(String updateBy) {
        this.status = 1;
        this.updateBy = updateBy;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getTotalScore() { return totalScore; }
    public void setTotalScore(Integer totalScore) { this.totalScore = totalScore; }
    public Integer getPassScore() { return passScore; }
    public void setPassScore(Integer passScore) { this.passScore = passScore; }
    public Integer getTimeLimit() { return timeLimit; }
    public void setTimeLimit(Integer timeLimit) { this.timeLimit = timeLimit; }
    public String getQuestionStructure() { return questionStructure; }
    public void setQuestionStructure(String questionStructure) { this.questionStructure = questionStructure; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getIsShuffle() { return isShuffle; }
    public void setIsShuffle(Integer isShuffle) { this.isShuffle = isShuffle; }
    public Integer getShowAnswer() { return showAnswer; }
    public void setShowAnswer(Integer showAnswer) { this.showAnswer = showAnswer; }
    public LocalDateTime getPublishTime() { return publishTime; }
    public void setPublishTime(LocalDateTime publishTime) { this.publishTime = publishTime; }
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
}
