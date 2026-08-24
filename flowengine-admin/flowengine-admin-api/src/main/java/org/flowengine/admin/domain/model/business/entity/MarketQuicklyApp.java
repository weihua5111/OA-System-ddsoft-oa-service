package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 市场快速应用 - 充血模型
 * <p>
 * 参照oa-jees… ConfigurationSettingApplicationQuickly实现
 *
 * @author ChenWeihua
 */
@Data
@TableName("sys_market_quickly_app")
public class MarketQuicklyApp implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 名称 */
    private String name;

    /** 应用名称 */
    private String appName;

    /** 类型 */
    private String type;

    /** 图片 */
    private String img;

    /** 图片1 */
    private String img1;

    /** 图片2 */
    private String img2;

    /** 应用列表 */
    private String appList;

    /** 分类ID */
    private Long classifyId;

    /** 关联用户ID(JSON数组) */
    private String userIds;

    /** 关联部门ID(JSON数组) */
    private String deptIds;

    /** 关联角色ID(JSON数组) */
    private String roleIds;

    /** 搜索用途 */
    private Integer searchFor;

    /** 是否启用 */
    private String enabled;

    /** 是否显示 */
    private Integer isShow;

    /** 背景颜色 */
    private String backgroundColor;

    /** 文字颜色 */
    private String textColor;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 删除标志：0-未删除，1-已删除 */
    private String delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 创建者 */
    private String createBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 更新者 */
    private String updateBy;

    /** 乐观锁版本 */
    private Long version;

    // ==================== 静态工厂方法 ====================

    public static MarketQuicklyApp create(String appName, String appIcon, String name, String operator) {
        MarketQuicklyApp app = new MarketQuicklyApp();
        app.appName = appName;
        app.img = appIcon;
        app.name = name;
        app.enabled = ENABLED;
        app.isShow = 1;
        app.sort = 0;
        app.createTime = LocalDateTime.now();
        app.createBy = operator;
        app.delFlag = "0";
        return app;
    }

    // ==================== 业务方法 ====================

    public void updateName(String newName) {
        this.name = newName;
    }

    public void updateAppName(String newAppName) {
        this.appName = newAppName;
    }

    public void updateIcon(String newIcon) {
        this.img = newIcon;
    }

    public void updateShowStatus(Integer isShow) {
        this.isShow = isShow;
    }

    public void enable() {
        this.enabled = ENABLED;
    }

    public void disable() {
        this.enabled = DISABLED;
    }

    public boolean isEnabled() {
        return ENABLED.equals(this.enabled);
    }

    public boolean isDisabled() {
        return !isEnabled();
    }

    public boolean isShow() {
        return this.isShow != null && this.isShow == 1;
    }

    // ==================== with方法（不可变更新） ====================

    public MarketQuicklyApp withName(String newName) {
        MarketQuicklyApp copy = new MarketQuicklyApp();
        copy.id = this.id;
        copy.name = newName;
        copy.appName = this.appName;
        copy.type = this.type;
        copy.img = this.img;
        copy.img1 = this.img1;
        copy.img2 = this.img2;
        copy.appList = this.appList;
        copy.classifyId = this.classifyId;
        copy.userIds = this.userIds;
        copy.deptIds = this.deptIds;
        copy.roleIds = this.roleIds;
        copy.searchFor = this.searchFor;
        copy.enabled = this.enabled;
        copy.isShow = this.isShow;
        copy.backgroundColor = this.backgroundColor;
        copy.textColor = this.textColor;
        copy.width = this.width;
        copy.height = this.height;
        copy.sort = this.sort;
        copy.remark = this.remark;
        copy.tenantId = this.tenantId;
        copy.delFlag = this.delFlag;
        copy.createTime = this.createTime;
        copy.createBy = this.createBy;
        copy.updateTime = this.updateTime;
        copy.updateBy = this.updateBy;
        copy.version = this.version;
        copy.deleted = this.deleted;
        return copy;
    }

    // ==================== 常量定义 ====================
    public static final String ENABLED = "1";
    public static final String DISABLED = "0";

    private Boolean deleted = false;
}

