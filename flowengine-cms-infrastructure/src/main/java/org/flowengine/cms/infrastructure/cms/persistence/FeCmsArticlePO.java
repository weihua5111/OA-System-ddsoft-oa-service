package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * CMS文章持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_article")
public class FeCmsArticlePO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** 文章标题 */
    private String articleTitle;

    /** 外部链接 */
    private String link;

    /** 标题颜色 */
    private String color;

    /** 文章图片 */
    private String articleImage;

    /** 文章关键字 */
    private String articleKeyword;

    /** 文章描述/摘要 */
    private String articleDescription;

    /** 文章内容 */
    private String articleContent;

    /** 权重 */
    private Integer weight;

    /** 权重过期时间 */
    private LocalDateTime weightDate;

    /** 阅读数 */
    private Integer viewCount;

    /** 点赞数 */
    private Integer likeCount;

    /** 评论数 */
    private Integer commentCount;

    /** 推荐位 */
    private String posid;

    /** 自定义内容视图 */
    private String customContentView;

    /** 视图参数 */
    private String viewConfig;

    /** 发布状态: 0-草稿 1-已发布 */
    private String publishStatus;

    /** 审核状态: 0-待审核 1-已审核 */
    private String auditStatus;

    /** 是否置顶: 0-是 1-否 */
    private String isTop;

    /** 是否推荐: 0-是 1-否 */
    private String isRecommend;

    /** 是否热门: 0-是 1-否 */
    private String isHot;

    /** 删除标记 */
    private String delFlag;

    /** 开始时间 */
    private LocalDateTime beginDate;

    /** 结束时间 */
    private LocalDateTime endDate;
}
