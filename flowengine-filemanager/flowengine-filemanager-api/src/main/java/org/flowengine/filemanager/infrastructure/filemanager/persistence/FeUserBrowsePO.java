package org.flowengine.filemanager.infrastructure.filemanager.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260603-用户浏览足迹 PO
 */
@Data
@TableName("fe_user_browse")
public class FeUserBrowsePO implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 浏览类型: file-文件, folder-文件夹, library-知识库 */
    private String browseType;

    /** 被浏览的文件/文件夹/知识库ID */
    private Long browseId;

    /** 浏览时间 */
    private LocalDateTime browseTime;

    /** IP地址 */
    private String ipAddress;

    /** 设备类型: pc-电脑, mobile-手机, tablet-平板 */
    private String deviceType;

    /** 浏览器UserAgent */
    private String userAgent;

    /** 浏览时长(秒) */
    private Integer browseDuration;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    public static final String BROWSE_TYPE_FILE = "file";
    public static final String BROWSE_TYPE_FOLDER = "folder";
    public static final String BROWSE_TYPE_LIBRARY = "library";

    public static final String DEVICE_TYPE_PC = "pc";
    public static final String DEVICE_TYPE_MOBILE = "mobile";
    public static final String DEVICE_TYPE_TABLET = "tablet";

    // Lombok @Data 手动生成方法
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getBrowseType() { return browseType; }
    public void setBrowseType(String browseType) { this.browseType = browseType; }

    public Long getBrowseId() { return browseId; }
    public void setBrowseId(Long browseId) { this.browseId = browseId; }

    public LocalDateTime getBrowseTime() { return browseTime; }
    public void setBrowseTime(LocalDateTime browseTime) { this.browseTime = browseTime; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public String getDeviceType() { return deviceType; }
    public void setDeviceType(String deviceType) { this.deviceType = deviceType; }

    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }

    public Integer getBrowseDuration() { return browseDuration; }
    public void setBrowseDuration(Integer browseDuration) { this.browseDuration = browseDuration; }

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
        return "FeUserBrowsePO{id=" + id + ", userId='" + userId + "', browseType='" + browseType + "', browseId=" + browseId + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FeUserBrowsePO)) return false;
        FeUserBrowsePO that = (FeUserBrowsePO) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
