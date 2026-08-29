package org.flowengine.cms.domain.model.cms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * 评论实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CmsComment extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public CmsComment() {
    }

    public CmsComment(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 文章ID */
    private Long articleId;

    /** 栏目ID */
    private Long categoryId;

    /** 评论内容 */
    private String content;

    /** 评论者名称 */
    private String name;

    /** 评论者IP */
    private String ip;

    /** 回复ID */
    private Long replyId;

    /** 删除标记 */
    @TableLogic
    private String delFlag;

    /** 审核状态 */
    private String auditStatus;

    /**
     * 是否已审核
     */
    public boolean isApproved() {
        return "1".equals(auditStatus);
    }
}