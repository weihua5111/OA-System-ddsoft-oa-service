package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 应用市场-应用更新DTO
 *
 * @author 陈伟华
 */
@Data
public class MarketAppUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 应用ID */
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

    /** 排序 */
    private Integer sort;

    /** 状态：0-禁用，1-启用 */
    private String status;
}
