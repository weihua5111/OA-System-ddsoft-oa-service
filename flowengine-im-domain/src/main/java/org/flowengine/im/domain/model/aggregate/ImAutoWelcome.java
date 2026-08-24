package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.WelcomeMessageType;
import org.flowengine.im.domain.model.value.WelcomeTriggerType;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImAutoWelcome - Auto Welcome Message Configuration Aggregate Root
 *
 * @author 陈伟华
 */
public class ImAutoWelcome implements Serializable {

    private static final long serialVersionUID = 1L;

    private String welcomeId;
    private String welcomeName;
    private String welcomeType;
    private WelcomeTriggerType triggerType;
    private String welcomeContent;
    private String welcomePicture;
    private String welcomeAudio;
    private Boolean isEnabled;
    private Integer priority;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;

    public ImAutoWelcome() {
    }

    public boolean isEnabled() {
        return Boolean.TRUE.equals(isEnabled);
    }

    public void enable() {
        this.isEnabled = true;
        this.updateTime = LocalDateTime.now();
    }

    public void disable() {
        this.isEnabled = false;
        this.updateTime = LocalDateTime.now();
    }

    public void markDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }

    public String getWelcomeId() {
        return welcomeId;
    }

    public void setWelcomeId(String welcomeId) {
        this.welcomeId = welcomeId;
    }

    public String getWelcomeName() {
        return welcomeName;
    }

    public void setWelcomeName(String welcomeName) {
        this.welcomeName = welcomeName;
    }

    public String getWelcomeType() {
        return welcomeType;
    }

    public void setWelcomeType(String welcomeType) {
        this.welcomeType = welcomeType;
    }

    public WelcomeTriggerType getTriggerType() {
        return triggerType;
    }

    public void setTriggerType(WelcomeTriggerType triggerType) {
        this.triggerType = triggerType;
    }

    public String getWelcomeContent() {
        return welcomeContent;
    }

    public void setWelcomeContent(String welcomeContent) {
        this.welcomeContent = welcomeContent;
    }

    public String getWelcomePicture() {
        return welcomePicture;
    }

    public void setWelcomePicture(String welcomePicture) {
        this.welcomePicture = welcomePicture;
    }

    public String getWelcomeAudio() {
        return welcomeAudio;
    }

    public void setWelcomeAudio(String welcomeAudio) {
        this.welcomeAudio = welcomeAudio;
    }

    public Boolean getIsEnabled() {
        return isEnabled;
    }

    public void setIsEnabled(Boolean isEnabled) {
        this.isEnabled = isEnabled;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public String getCreateBy() {
        return createBy;
    }

    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getUpdateBy() {
        return updateBy;
    }

    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
