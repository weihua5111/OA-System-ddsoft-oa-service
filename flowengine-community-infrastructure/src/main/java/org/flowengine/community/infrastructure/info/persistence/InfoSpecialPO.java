package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息专题表（对齐旧系统专题域 article_setting/special，全新表）
 * <p>
 * 专题用于将分散的文章组织成主题页面，含封面与展示样式配置；
 * 样式类字段保留旧前端 article_setting 语义，方便将来数据迁移。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_special")
public class InfoSpecialPO extends CommunityBasePO {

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

    /** 展示样式(1图文 2列表等，对齐旧style) */
    private String style;

    /** 字体大小 */
    private String fontSize;

    /** 标题背景(0无 1色 2图) */
    private String titleBackground;

    /** 标题背景色(支持渐变JSON) */
    private String titleBackgroundColor;

    /** 标题背景图URL */
    private String titleBackgroundImageUrl;

    /** 封面图URL(多图逗号分隔) */
    private String coverImageUrl;

    /** Logo图URL */
    private String logoImageUrl;

    /** 中间展示图组(JSON数组[{img,url}]) */
    private String middleImageUrl;

    /** 关联应用(JSON数组) */
    private String application;

    /** 是否显示(1显示 0隐藏) */
    private String isDisplay;

    /** 应用区背景(0无 1色 2图) */
    private String settingBackground;

    /** 应用区背景色(支持渐变JSON) */
    private String settingBackgroundColor;

    /** 应用区背景图URL */
    private String settingBackgroundImageUrl;

    /** 关联专题ID列表(JSON数组) */
    private String relatedTopic;

    /** 专题简介(富文本) */
    private String description;

    /** 选择栏目与分类配置(JSON数组[{columnId,classifyIds}]) */
    private String selectColumnType;

    /** 新建人姓名 */
    private String createName;

    /** 排序号（越小越靠前） */
    private Integer sort;

    /** 状态(1启用 0停用，冗余is_display对齐运营语义) */
    private String status;
}