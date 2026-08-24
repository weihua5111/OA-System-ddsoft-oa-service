package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CMS 文章（ArticleSelector 选择来源）
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_cms_article")
public class CmsArticle implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long columnId;
    private String title;
    private String summary;
    private String cover;
    private String author;
    private LocalDateTime publishDate;
    private Integer viewCount;
    private String status;
    private String content;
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

    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_DRAFT = "draft";
}