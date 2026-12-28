package org.flowengine.infrastructure.im.po;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import org.flowengine.im.domain.model.row.ImGroupQuickApp;

import java.time.LocalDateTime;

/**
 * 第二十波 im9 R6-9：实现 domain 行结构契约 {@link ImGroupQuickApp}。
 *
 * <p>20261227-chenweihua：显式绑定真实表 im_group_quick_app 与 varchar 主键 quick_app_id。
 * 原 PO 未加 @TableName，MP 按类名推导成 im_group_quick_app_p_o，且把非表列 id 当主键插入，
 * 群快捷应用创建恒报 relation "im_group_quick_app_p_o" does not exist。</p>
 */
@Data
@TableName("im_group_quick_app")
public class ImGroupQuickAppPO implements ImGroupQuickApp {
    private String groupId;
    @TableId(value = "quick_app_id", type = IdType.INPUT)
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
    @TableLogic
    private Integer delFlag;
    private String tenantId;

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
