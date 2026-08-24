package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用市场设置实体
 * 迁移自jeespring-framework/MarketAppSetting/MarketAppSettings.java
 */
@Data
@TableName("fe_admin_market_app_settings")
public class AdminMarketAppSettings implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 是否免登录 */
    private Integer isfreelogin;

    /** 名称 */
    private String name;

    /** Logo */
    private String logo;

    /** 市场菜单 */
    private String marketmenu;

    /** 市场轮播1 */
    private String marketcarousel1;

    /** 市场轮播2 */
    private String marketcarousel2;

    /** 系统栏目 */
    private String systemcolumns;

    /** 应用设置类型 */
    private String appsettingtype;

    /** 选择应用 */
    private String selectedapp;

    /** 应用轮播1 */
    private String appcarousel1;

    /** 应用轮播2 */
    private String appcarousel2;

    /** 表单设置类型 */
    private String formsettingtype;

    /** 选择表单 */
    private String selectedform;

    /** 表单轮播1 */
    private String formcarousel1;

    /** 流程设置类型 */
    private String processsettingtype;

    /** 选择流程 */
    private String selectedprocess;

    /** 流程轮播1 */
    private String processcarousel1;

    /** 创建者 */
    private String creator;

    /** 创建时间 */
    private LocalDateTime creationtime;

    /** 应用名称 */
    private String appname;

    /** 表单名称 */
    private String formname;

    /** 流程名称 */
    private String flowname;

    /** 备注 */
    private String remark;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志（0:正常, 1:删除） */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
