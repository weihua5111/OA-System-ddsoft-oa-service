package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImMessageSearchHistory - Message Search History Aggregate Root
 *
 * @author 陈伟华
 */
public class ImMessageSearchHistory implements Serializable {

    private static final long serialVersionUID = 1L;

    private String searchId;
    private String userId;
    private String searchKeyword;
    private String searchType;
    private String sessionId;
    private String sessionType;
    private Integer resultCount;
    private Long searchDuration;
    private LocalDateTime createTime;
    private Integer delFlag;

    public ImMessageSearchHistory() {
    }

    public ImMessageSearchHistory(String searchId, String userId, String searchKeyword,
            String searchType, String sessionId, String sessionType, Integer resultCount,
            Long searchDuration, LocalDateTime createTime, Integer delFlag) {
        this.searchId = searchId;
        this.userId = userId;
        this.searchKeyword = searchKeyword;
        this.searchType = searchType;
        this.sessionId = sessionId;
        this.sessionType = sessionType;
        this.resultCount = resultCount;
        this.searchDuration = searchDuration;
        this.createTime = createTime;
        this.delFlag = delFlag;
    }

    public String getSearchId() {
        return searchId;
    }

    public void setSearchId(String searchId) {
        this.searchId = searchId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getSearchKeyword() {
        return searchKeyword;
    }

    public void setSearchKeyword(String searchKeyword) {
        this.searchKeyword = searchKeyword;
    }

    public String getSearchType() {
        return searchType;
    }

    public void setSearchType(String searchType) {
        this.searchType = searchType;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getSessionType() {
        return sessionType;
    }

    public void setSessionType(String sessionType) {
        this.sessionType = sessionType;
    }

    public Integer getResultCount() {
        return resultCount;
    }

    public void setResultCount(Integer resultCount) {
        this.resultCount = resultCount;
    }

    public Long getSearchDuration() {
        return searchDuration;
    }

    public void setSearchDuration(Long searchDuration) {
        this.searchDuration = searchDuration;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public Integer getDelFlag() {
        return delFlag;
    }

    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }
}
