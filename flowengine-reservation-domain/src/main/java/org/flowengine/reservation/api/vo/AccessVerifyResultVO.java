package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 门禁核验出参。P0 §1.4 冻结：allow/reason/zones/orderId。
 * 前端 access-verify 页据 allow 显示放行绿 / 拒绝红 + reason。
 */
@Data
@Schema(description = "门禁核验结果")
public class AccessVerifyResultVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "是否放行")
    private Boolean allow;

    @Schema(description = "放行为 PASS，拒绝为可读中文原因")
    private String reason;

    @Schema(description = "可通行区域 JSON")
    private String zones;

    @Schema(description = "关联订单")
    private String orderId;
}
