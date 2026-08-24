package org.flowengine.community.application.community.dto;

import lombok.Data;

/**
 * 文章审核 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ArticleAuditDTO {

    /**
     * 文章关联ID
     */
    private Long articleRelationId;

    /**
     * 审核操作：1-通过 0-拒绝
     */
    private Integer operate;

    /**
     * 审核备注
     */
    private String auditRemark;
}
