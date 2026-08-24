package org.flowengine.im.domain.model.aggregate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * ImHotspotCache - Hotspot Cache Aggregate Root
 *
 * @author 陈伟华
 */
public class ImHotspotCache implements Serializable {

    private static final long serialVersionUID = 1L;

    private String hotspotId;
    private String cacheKey;
    private String cacheValue;
    private String cacheType;
    private Long hitCount;
    private LocalDateTime lastAccessTime;
    private String accessHistory;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public ImHotspotCache() {
    }

    public ImHotspotCache(String hotspotId, String cacheKey, String cacheValue, String cacheType,
            Long hitCount, LocalDateTime lastAccessTime, String accessHistory,
            LocalDateTime expireTime, LocalDateTime createTime, LocalDateTime updateTime,
            Integer delFlag) {
        this.hotspotId = hotspotId;
        this.cacheKey = cacheKey;
        this.cacheValue = cacheValue;
        this.cacheType = cacheType;
        this.hitCount = hitCount;
        this.lastAccessTime = lastAccessTime;
        this.accessHistory = accessHistory;
        this.expireTime = expireTime;
        this.createTime = createTime;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    public String getHotspotId() {
        return hotspotId;
    }

    public void setHotspotId(String hotspotId) {
        this.hotspotId = hotspotId;
    }

    public String getCacheKey() {
        return cacheKey;
    }

    public void setCacheKey(String cacheKey) {
        this.cacheKey = cacheKey;
    }

    public String getCacheValue() {
        return cacheValue;
    }

    public void setCacheValue(String cacheValue) {
        this.cacheValue = cacheValue;
    }

    public String getCacheType() {
        return cacheType;
    }

    public void setCacheType(String cacheType) {
        this.cacheType = cacheType;
    }

    public Long getHitCount() {
        return hitCount;
    }

    public void setHitCount(Long hitCount) {
        this.hitCount = hitCount;
    }

    public LocalDateTime getLastAccessTime() {
        return lastAccessTime;
    }

    public void setLastAccessTime(LocalDateTime lastAccessTime) {
        this.lastAccessTime = lastAccessTime;
    }

    public String getAccessHistory() {
        return accessHistory;
    }

    public void setAccessHistory(String accessHistory) {
        this.accessHistory = accessHistory;
    }

    public LocalDateTime getExpireTime() {
        return expireTime;
    }

    public void setExpireTime(LocalDateTime expireTime) {
        this.expireTime = expireTime;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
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
