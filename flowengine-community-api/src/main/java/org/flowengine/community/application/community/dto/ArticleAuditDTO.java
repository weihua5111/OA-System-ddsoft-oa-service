package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文章审核 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "文章审核DTO")
public class ArticleAuditDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public ArticleAuditDTO() {}

    @Schema(description = "文章关联ID")
    private Long articleRelationId;

    @Schema(description = "审核状态: 0-拒绝, 1-通过")
    private Integer status;

    @Schema(description = "拒绝原因")
    private String rejectReason;

    @Schema(description = "操作类型")
    private Integer operate;
}
