package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务审核历史VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "业务审核历史VO")
public class BusinessAuditHistoryVO {

    @Schema(description = "历史ID")
    private Long id;

    @Schema(description = "业务ID")
    private Long businessId;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "审核节点名称")
    private String nodeName;

    @Schema(description = "审核状态")
    private String auditStatus;

    @Schema(description = "审核结果")
    private String auditResult;

    @Schema(description = "审核意见")
    private String auditComment;

    @Schema(description = "审核人ID")
    private Long auditorId;

    @Schema(description = "审核人名称")
    private String auditorName;

    @Schema(description = "审核时间")
    private LocalDateTime auditTime;

    @Schema(description = "耗时(分钟)")
    private Long durationMinutes;
}
