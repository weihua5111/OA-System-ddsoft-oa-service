package org.flowengine.cms.domain.model.cms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 文章聚合根实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CmsArticle extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public CmsArticle() {
    }

    public CmsArticle(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 栏目ID */
    private Long categoryId;

    /** 标题 */
    private String title;

    /** 外部链接 */
    private String link;

    /** 标题颜色 */
    private String color;

    /** 文章图片 */
    private String image;

    /** 关键字 */
    private String keywords;

    /** 描述/摘要 */
    private String description;

    /** 权重 */
    private Integer weight;

    /** 权重过期时间 */
    private LocalDateTime weightDate;

    /** 点击数 */
    private Integer hits;

    /** 推荐位 */
    private String posid;

    /** 自定义内容视图 */
    private String customContentView;

    /** 视图参数 */
    private String viewConfig;

    /** 文章内容 */
    private String content;

    /** 发布状态: 0-草稿 1-已发布 */
    private String publishStatus;

    /** 审核状态: 0-待审核 1-已审核 */
    private String auditStatus;

    /** 置顶状态: 0-否 1-是 */
    private String topStatus;

    /** 推荐状态: 0-否 1-是 */
    private String recommendStatus;

    /** 删除标记 */
    @TableLogic
    private String delFlag;

    /** 开始时间 */
    private LocalDateTime beginDate;

    /** 结束时间 */
    private LocalDateTime endDate;

    /** 默认模板 */
    public static final String DEFAULT_TEMPLATE = "frontViewArticle";

    /** 已发布状态 */
    public static final String STATUS_PUBLISHED = "1";

    /** 草稿状态 */
    public static final String STATUS_DRAFT = "0";

    /** 已删除状态 */
    public static final String DEL_FLAG_DELETE = "1";

    /** 待审核状态 */
    public static final String AUDIT_PENDING = "0";

    /** 已审核状态 */
    public static final String AUDIT_APPROVED = "1";

    /**
     * 是否已发布
     */
    public boolean isPublished() {
        return STATUS_PUBLISHED.equals(publishStatus);
    }

    /**
     * 是否已审核
     */
    public boolean isApproved() {
        return AUDIT_APPROVED.equals(auditStatus);
    }

    /**
     * 是否置顶
     */
    public boolean isTopped() {
        return "1".equals(topStatus);
    }

    /**
     * 是否推荐
     */
    public boolean isRecommended() {
        return "1".equals(recommendStatus);
    }

    /**
     * 是否在有效期内
     */
    public boolean isValid() {
        LocalDateTime now = LocalDateTime.now();
        if (beginDate != null && now.isBefore(beginDate)) {
            return false;
        }
        if (endDate != null && now.isAfter(endDate)) {
            return false;
        }
        return true;
    }
}