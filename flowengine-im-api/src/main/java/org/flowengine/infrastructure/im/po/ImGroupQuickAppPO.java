package org.flowengine.infrastructure.im.po;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImGroupQuickAppPO {
    private Long id;
    private String groupId;
    private String quickAppId;
    private String appName;
    private String appIcon;
    private String appUrl;
    private String appType;
    private String appConfig;
    private Integer displayOrder;
    private Boolean isEnabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private String createBy;
    private String updateBy;

    public String getQuickAppId() {
        return quickAppId;
    }

    public int getIsEnabled() {
        return isEnabled != null && isEnabled ? 1 : 0;
    }

    public void setIsEnabled(int enabled) {
        this.isEnabled = enabled != 0;
    }

    public void setIsEnabled(Boolean enabled) {
        this.isEnabled = enabled;
    }

    public void setDisplayOrder(int order) {
        this.displayOrder = order;
    }
}
