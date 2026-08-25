package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 营销文章 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketArticleVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 封面图 */
    private String coverImage;

    /** 作者ID */
    private Long authorId;

    /** 作者名称 */
    private String authorName;

    /** 文章类型: 1-论坛帖子 2-课程 3-通知 */
    private String articleType;

    /** 模块ID */
    private String moduleId;

    /** 栏目ID */
    private String columnId;

    /** 分类ID */
    private String classId;

    /** 标签(逗号分隔) */
    private String tags;

    /** 阅读数 */
    private Integer views;

    /** 点赞数 */
    private Integer likes;

    /** 回复数 */
    private Integer replies;

    /** 是否置顶: 0-否 1-是 */
    private Integer isTop;

    /** 是否加精: 0-否 1-是 */
    private Integer isFine;

    /** 状态: 0-草稿 1-已发布 */
    private Integer status;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
