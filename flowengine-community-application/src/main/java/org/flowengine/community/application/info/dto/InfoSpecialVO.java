package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息专题 VO（专题详情/列表展示）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息专题")
public class InfoSpecialVO {

    /** 专题ID */
    private Long id;

    /** 专题名称 */
    private String specialName;

    /** 专题分类 */
    private String topicCategory;

    /** 轮播栏目ID */
    private String carouselColumn;

    /** 专题页标题 */
    private String title;

    /** 主题颜色 */
    private String color;

    /** 展示样式 */
    private String style;

    /** 字体大小 */
    private String fontSize;

    /** 标题背景 */
    private String titleBackground;

    /** 标题背景色 */
    private String titleBackgroundColor;

    /** 标题背景图URL */
    private String titleBackgroundImageUrl;

    /** 封面图URL */
    private String coverImageUrl;

    /** Logo图URL */
    private String logoImageUrl;

    /** 中间展示图组(JSON) */
    private String middleImageUrl;

    /** 关联应用(JSON) */
    private String application;

    /** 是否显示 */
    private String isDisplay;

    /** 应用区背景 */
    private String settingBackground;

    /** 应用区背景色 */
    private String settingBackgroundColor;

    /** 应用区背景图URL */
    private String settingBackgroundImageUrl;

    /** 关联专题ID列表(JSON) */
    private String relatedTopic;

    /** 专题简介(富文本) */
    private String description;

    /** 选择栏目与分类配置(JSON) */
    private String selectColumnType;

    /** 新建人姓名 */
    private String createName;

    /** 排序号 */
    private Integer sort;

    /** 状态 */
    private String status;

    /** 创建时间 */
    private java.time.LocalDateTime createTime;
}