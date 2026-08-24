package org.flowengine.admin.domain.model.market.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 应用市场-应用实体
 * 对应前端 MarketApp 接口
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_market_app")
public class MarketAppEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 应用名称 */
    private String appName;

    /** 应用分组编码 */
    private String appGroup;

    /** 应用分组名称 */
    private String appGroupName;

    /** 应用名词/副标题 */
    private String appNoun;

    /** 网页图标URL */
    private String webIcon;

    /** 价格 */
    private BigDecimal price;

    /** 试用版本 */
    private String trialVersion;

    /** 是否二级应用：0-否，1-是 */
    private String twoLevelApp;

    /** 是否推荐：0-否，1-是 */
    private String recommend;

    /** 是否精品：0-否，1-是 */
    private String boutique;

    /** 是否精选：0-否，1-是 */
    private String selected;

    /** 应用描述 */
    private String description;

    /** 详细描述/功能介绍 */
    private String detailDescription;

    /** 应用截图(JSON数组) */
    private String screenshots;

    /** 版本号 */
    private String version;

    /** 最低版本要求 */
    private String minVersion;

    /** 开发者名称 */
    private String developer;

    /** 联系方式 */
    private String contact;

    /** 官网URL */
    private String website;

    /** 安装次数 */
    private Integer installCount;

    /** 排序 */
    private Integer sort;

    /** 状态：0-禁用，1-启用 */
    private String status;

    /** 是否已安装(当前租户) */
    @TableField(exist = false)
    private String installed;

    /** 租户ID */
    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    public static final String STATUS_ENABLED = "1";
    public static final String STATUS_DISABLED = "0";

    public static final String YES = "1";
    public static final String NO = "0";
}

