package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * 信息文章批量审核 DTO
 * <p>
 * 依赖 / 被依赖 / 约束：
 * 依赖：无（纯入参）。
 * 被依赖：InfoManageController#batchAudit → InfoArticleService#batchAudit。
 * 约束：单批上限 100 条，与列表页分页上限一致，避免一次提交把审核事务拖成长事务；
 * 与单条审核用的 {@link InfoAuditDTO} 分开，是因为后者的 id 是 @NotNull 必填，
 * 批量场景没有单一 id，放宽它会让单条审核丢掉必填保护。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息文章批量审核")
public class InfoBatchAuditDTO {

    /** 被审核的文章ID列表 */
    @NotEmpty(message = "文章ID列表不能为空")
    @Size(max = 100, message = "单次批量审核最多100条")
    @Schema(description = "文章ID列表", requiredMode = Schema.RequiredMode.REQUIRED)
    private List<Long> ids;

    /** 审核结果：1通过 2拒绝 */
    @NotBlank(message = "审核结果不能为空")
    @Schema(description = "审核结果：1通过 2拒绝", requiredMode = Schema.RequiredMode.REQUIRED)
    private String auditStatus;

    /** 审核意见（整批共用） */
    @Schema(description = "审核意见")
    private String auditRemark;
}
