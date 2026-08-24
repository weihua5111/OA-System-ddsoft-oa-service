package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.ReplyMatchMode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImAutoReplyExpandSetting - Auto Reply Expand Rule Aggregate Root
 *
 * <p>Automatic reply expansion rules support:
 * <ul>
 *   <li>EXACT - Exact keyword match</li>
 *   <li>FUZZY - Fuzzy keyword match (contains)</li>
 *   <li>REGEX - Regular expression match</li>
 * </ul>
 *
 * @author ChenWeihua
 */
public class ImAutoReplyExpandSetting implements Serializable {

    private static final long serialVersionUID = 1L;

    private String settingId;
    private String settingName;
    private String assistantId;
    private String keyword;
    private String keywordType;
    private String replyContent;
    private String replyType;
    private String mediaUrl;
    private Integer priority;
    private Integer matchCount;
    private Boolean isEnabled;
    private Boolean isSystem;
    private Integer responseDelay;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String remark;

    public ImAutoReplyExpandSetting() {
    }

    public ImAutoReplyExpandSetting(String settingId, String settingName, String assistantId,
            String keyword, String keywordType, String replyContent, String replyType,
            String mediaUrl, Integer priority, Integer matchCount, Boolean isEnabled,
            Boolean isSystem, Integer responseDelay, String createBy, LocalDateTime createTime,
            String updateBy, LocalDateTime updateTime, String delFlag, String remark) {
        this.settingId = settingId;
        this.settingName = settingName;
        this.assistantId = assistantId;
        this.keyword = keyword;
        this.keywordType = keywordType;
        this.replyContent = replyContent;
        this.replyType = replyType;
        this.mediaUrl = mediaUrl;
        this.priority = priority != null ? priority : 0;
        this.matchCount = matchCount != null ? matchCount : 0;
        this.isEnabled = isEnabled != null ? isEnabled : true;
        this.isSystem = isSystem != null ? isSystem : false;
        this.responseDelay = responseDelay != null ? responseDelay : 0;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
        this.remark = remark;
    }

    /**
     * Check if the message matches this rule.
     */
    public boolean match(String message) {
        if (keyword == null || keyword.isBlank() || message == null || message.isBlank()) {
            return false;
        }

        ReplyMatchMode mode = ReplyMatchMode.fromCode(keywordType);
        String normalizedMessage = message.trim();
        String normalizedKeyword = keyword.trim();

        if (mode.isExact()) {
            return normalizedMessage.equalsIgnoreCase(normalizedKeyword);
        } else if (mode.isFuzzy()) {
            return normalizedMessage.toLowerCase().contains(normalizedKeyword.toLowerCase());
        } else if (mode.isRegex()) {
            try {
                java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                    normalizedKeyword, java.util.regex.Pattern.CASE_INSENSITIVE);
                return pattern.matcher(normalizedMessage).find();
            } catch (java.util.regex.PatternSyntaxException e) {
                return false;
            }
        }
        return false;
    }

    /**
     * Increment match count.
     */
    public void incrementMatchCount() {
        this.matchCount = (this.matchCount == null ? 0 : this.matchCount) + 1;
    }

    /**
     * Enable this rule.
     */
    public void enable() {
        this.isEnabled = true;
    }

    /**
     * Disable this rule.
     */
    public void disable() {
        this.isEnabled = false;
    }

    /**
     * Update priority.
     */
    public void updatePriority(Integer newPriority) {
        if (newPriority != null) {
            this.priority = newPriority;
        }
    }

    // Getters and Setters
    public String getSettingId() {
        return settingId;
    }

    public void setSettingId(String settingId) {
        this.settingId = settingId;
    }

    public String getSettingName() {
        return settingName;
    }

    public void setSettingName(String settingName) {
        this.settingName = settingName;
    }

    public String getAssistantId() {
        return assistantId;
    }

    public void setAssistantId(String assistantId) {
        this.assistantId = assistantId;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getKeywordType() {
        return keywordType;
    }

    public void setKeywordType(String keywordType) {
        this.keywordType = keywordType;
    }

    public String getReplyContent() {
        return replyContent;
    }

    public void setReplyContent(String replyContent) {
        this.replyContent = replyContent;
    }

    public String getReplyType() {
        return replyType;
    }

    public void setReplyType(String replyType) {
        this.replyType = replyType;
    }

    public String getMediaUrl() {
        return mediaUrl;
    }

    public void setMediaUrl(String mediaUrl) {
        this.mediaUrl = mediaUrl;
    }

    public Integer getPriority() {
        return priority != null ? priority : 0;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public Integer getMatchCount() {
        return matchCount != null ? matchCount : 0;
    }

    public void setMatchCount(Integer matchCount) {
        this.matchCount = matchCount;
    }

    public Boolean getIsEnabled() {
        return isEnabled != null ? isEnabled : true;
    }

    public void setIsEnabled(Boolean isEnabled) {
        this.isEnabled = isEnabled;
    }

    public Boolean getIsSystem() {
        return isSystem != null ? isSystem : false;
    }

    public void setIsSystem(Boolean isSystem) {
        this.isSystem = isSystem;
    }

    public Integer getResponseDelay() {
        return responseDelay != null ? responseDelay : 0;
    }

    public void setResponseDelay(Integer responseDelay) {
        this.responseDelay = responseDelay;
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

    public String getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
