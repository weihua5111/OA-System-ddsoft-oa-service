package org.flowengine.infrastructure.im.po;
import lombok.Data;
import org.flowengine.im.domain.model.row.ImGroupQuickApp;

import java.time.LocalDateTime;

/**
 * 第二十波 im9 R6-9：实现 domain 行结构契约 {@link ImGroupQuickApp}，
 * 字段与 MyBatis 映射零改动，方法由 Lombok/手写实现天然满足接口。
 */
@Data
public class ImGroupQuickAppPO implements ImGroupQuickApp {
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
