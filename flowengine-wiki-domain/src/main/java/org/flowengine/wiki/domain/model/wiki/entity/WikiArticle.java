package org.flowengine.wiki.domain.model.wiki.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 词条聚合根实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WikiArticle extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public WikiArticle() {
    }

    public WikiArticle(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 词条标题 */
    private String entryTitle;

    /** 词条内容(富文本/HTML) */
    private String entryContent;

    /** 分类ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 标签(JSON数组) */
    private String tags;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userPhoto;

    /** 版本号 */
    private Integer version;

    /** 阅读次数 */
    private Integer readCount;

    /** 点赞次数 */
    private Integer likeCount;

    /** 收藏次数 */
    private Integer favoriteCount;

    /** 状态: draft-草稿, published-已发布, deleted-已删除 */
    private String status;

    /** 审核状态: pending-待审核, approved-已通过, rejected-已拒绝 */
    private String auditStatus;

    /** 是否置顶: 0-否 1-是 */
    private String topStatus;

    /** 是否精华: 0-否 1-是 */
    private String essenceStatus;

    /** 删除标记 */
    @TableLogic
    private String delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 词条状态-草稿 */
    public static final String STATUS_DRAFT = "draft";

    /** 词条状态-已发布 */
    public static final String STATUS_PUBLISHED = "published";

    /** 词条状态-已删除 */
    public static final String STATUS_DELETED = "deleted";

    /** 审核状态-待审核 */
    public static final String AUDIT_PENDING = "pending";

    /** 审核状态-已通过 */
    public static final String AUDIT_APPROVED = "approved";

    /** 审核状态-已拒绝 */
    public static final String AUDIT_REJECTED = "rejected";

    /**
     * 是否已发布
     */
    public boolean isPublished() {
        return STATUS_PUBLISHED.equals(status);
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
     * 是否精华
     */
    public boolean isEssence() {
        return "1".equals(essenceStatus);
    }

    /**
     * 转换为标签列表
     */
    public List<String> getTagList() {
        if (tags == null || tags.isBlank()) {
            return List.of();
        }
        return List.of(tags.replaceAll("[\\[\\]\"]", "").split(","));
    }

    /**
     * 设置标签列表
     */
    public void setTagList(List<String> tagList) {
        if (tagList == null || tagList.isEmpty()) {
            this.tags = "[]";
        } else {
            this.tags = "\"" + String.join("\",\"", tagList) + "\"";
        }
    }
}
