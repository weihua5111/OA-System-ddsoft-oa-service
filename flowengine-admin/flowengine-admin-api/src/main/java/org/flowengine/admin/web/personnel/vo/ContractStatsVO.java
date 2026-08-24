package org.flowengine.admin.web.personnel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 合同统计 VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "合同统计")
public class ContractStatsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "正式合同数量")
    private Integer formalCount = 0;

    @Schema(description = "临时合同数量")
    private Integer tempCount = 0;

    @Schema(description = "实习协议数量")
    private Integer internCount = 0;

    @Schema(description = "劳务合同数量")
    private Integer laborCount = 0;

    @Schema(description = "即将到期数量(30天内)")
    private Integer expiringCount = 0;

    @Schema(description = "已过期数量")
    private Integer expiredCount = 0;

    @Schema(description = "待签署数量")
    private Integer pendingSignCount = 0;

    @Schema(description = "执行中数量")
    private Integer executingCount = 0;

    @Schema(description = "已终止数量")
    private Integer terminatedCount = 0;

    @Schema(description = "本月到期数量")
    private Integer thisMonthExpiringCount = 0;

    @Schema(description = "合同总数")
    private Integer totalCount = 0;
}
