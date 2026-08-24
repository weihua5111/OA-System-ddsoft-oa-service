package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-用户关注 PO
 */
@Data
@TableName("fe_user_follow")
public class FeUserFollowPO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关注者用户ID */
    private String userId;

    /** 关注类型: 1-关注用户 2-关注文件 3-关注文库 */
    private String followType;

    /** 被关注的用户/文件/文库ID */
    private String followId;

    /** 粉丝数量 */
    private Integer followCount;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getFollowType() { return followType; }
    public void setFollowType(String followType) { this.followType = followType; }

    public String getFollowId() { return followId; }
    public void setFollowId(String followId) { this.followId = followId; }

    public Integer getFollowCount() { return followCount; }
    public void setFollowCount(Integer followCount) { this.followCount = followCount; }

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

    @Override
    public String toString() {
        return "FeUserFollowPO{id=" + id + ", userId='" + userId + "', followType='" + followType + "', followId='" + followId + "'}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeUserFollowPO)) return false;
        FeUserFollowPO that = (FeUserFollowPO) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
