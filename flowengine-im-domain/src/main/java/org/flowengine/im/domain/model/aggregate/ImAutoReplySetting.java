package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImAutoReplySetting - Auto-Reply Configuration Aggregate Root
 *
 * @author 陈伟华
 */
public class ImAutoReplySetting implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String replyType;
    private String keyword;
    private String keywordLogic;
    private String replyContent;
    private String replyType2;
    private String replyContent2;
    private String replyType3;
    private String replyContent3;
    private Integer priority;
    private Integer isOpen;
    private String matchMode;
    private String beginTime;
    private String endTime;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public ImAutoReplySetting() {
    }

    public ImAutoReplySetting(String id, String replyType, String keyword, String keywordLogic,
            String replyContent, String replyType2, String replyContent2, String replyType3,
            String replyContent3, Integer priority, Integer isOpen, String matchMode,
            String beginTime, String endTime, String createBy, LocalDateTime createTime,
            String updateBy, LocalDateTime updateTime, Integer delFlag) {
        this.id = id;
        this.replyType = replyType;
        this.keyword = keyword;
        this.keywordLogic = keywordLogic;
        this.replyContent = replyContent;
        this.replyType2 = replyType2;
        this.replyContent2 = replyContent2;
        this.replyType3 = replyType3;
        this.replyContent3 = replyContent3;
        this.priority = priority;
        this.isOpen = isOpen;
        this.matchMode = matchMode;
        this.beginTime = beginTime;
        this.endTime = endTime;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getReplyType() {
        return replyType;
    }

    public void setReplyType(String replyType) {
        this.replyType = replyType;
    }

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getKeywordLogic() {
        return keywordLogic;
    }

    public void setKeywordLogic(String keywordLogic) {
        this.keywordLogic = keywordLogic;
    }

    public String getReplyContent() {
        return replyContent;
    }

    public void setReplyContent(String replyContent) {
        this.replyContent = replyContent;
    }

    public String getReplyType2() {
        return replyType2;
    }

    public void setReplyType2(String replyType2) {
        this.replyType2 = replyType2;
    }

    public String getReplyContent2() {
        return replyContent2;
    }

    public void setReplyContent2(String replyContent2) {
        this.replyContent2 = replyContent2;
    }

    public String getReplyType3() {
        return replyType3;
    }

    public void setReplyType3(String replyType3) {
        this.replyType3 = replyType3;
    }

    public String getReplyContent3() {
        return replyContent3;
    }

    public void setReplyContent3(String replyContent3) {
        this.replyContent3 = replyContent3;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public Integer getIsOpen() {
        return isOpen;
    }

    public void setIsOpen(Integer isOpen) {
        this.isOpen = isOpen;
    }

    public String getMatchMode() {
        return matchMode;
    }

    public void setMatchMode(String matchMode) {
        this.matchMode = matchMode;
    }

    public String getBeginTime() {
        return beginTime;
    }

    public void setBeginTime(String beginTime) {
        this.beginTime = beginTime;
    }

    public String getEndTime() {
        return endTime;
    }

    public void setEndTime(String endTime) {
        this.endTime = endTime;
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
}
