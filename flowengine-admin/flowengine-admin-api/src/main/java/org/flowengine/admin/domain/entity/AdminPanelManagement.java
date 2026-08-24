package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟-面板管理实体
 * 迁移自jeespring-framework/panelManagement/PanelManagement.java
 * 支持多种面板类型：应用面板、应用代办面板、栏目类型面板、动态数据面板、头像面板、图册面板、日历面板、消息门面板、组合面板、功能面板、URL连接面板
 */
@Data
@TableName("fe_admin_panel_management")
public class AdminPanelManagement implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 面板名称 */
    private String name;

    /** 面板参数(JSON格式配置数据) */
    private String parameter;

    /** 面板类型：dataPanel动态数据面板、appPanel应用面板 */
    private String type;

    /** 面板名称开关 */
    private String nameSwitch;

    /** 用户名 */
    private String userName;

    // 应用面板
    private String selectApp;
    private String appCss;
    private String isShowType;
    private String typeLayout;
    private String customAdd;

    // 应用代办面板
    private String selectFlow;
    private String isCheckDB;
    private String isCheckDBName;
    private String isCheckYB;
    private String isCheckYBName;
    private String isCheckCS;
    private String isCheckCSName;
    private String importance;
    private String isShowMore;
    private String customColumns;

    // 栏目类型面板
    private String selectCloumn;
    private String selectLayout;
    private String showCarousel;
    private String carouselSource;
    private String carouselTypeSource;
    private String carouselIsShowMore;

    // 动态数据面板
    private String dynamicData;

    // 头像面板
    private String headDB;
    private String headDBName;
    private String headYB;
    private String headYBName;
    private String headCS;
    private String headCSName;
    private String headXX;
    private String headXXName;
    private String headCustom;

    // 图册面板
    private String isAtlas;
    private String selectAtlasCss;
    private String isShowAtlasTitle;

    // 日历面板
    private String calendarSource;
    private String calendarCss;
    private String isCalendar;

    // 消息门面板
    private String newsType;

    // 组合面板
    private String selectPanel;
    private String panelLayout;
    private String panelCss;
    private String panelIsShowMore;
    private String panelCustomName;

    // 功能面板
    private String selectFunction;
    private String selectFunctionCloumn;
    private String functionIsShowMore;
    private String functionCustomName;

    // URL连接面板
    private String url;
    private String urlIsShowMore;
    private String urlCustomName;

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
