package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 值班统计DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "值班统计DTO")
public class DutyStatsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "白班数量")
    private Integer dayShiftCount;

    @Schema(description = "夜班数量")
    private Integer nightShiftCount;

    @Schema(description = "我的值班次数")
    private Integer myShiftCount;
}
