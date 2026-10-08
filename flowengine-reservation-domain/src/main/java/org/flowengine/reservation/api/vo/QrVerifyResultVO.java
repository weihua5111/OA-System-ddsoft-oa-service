package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 扫码核验出参（核验端展示用）。P0 §1.4 冻结字段：
 * valid/orderId/credentialType/zones/validTo/consumed/reason。
 */
@Data
@Schema(description = "扫码核验结果")
public class QrVerifyResultVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "是否有效")
    private Boolean valid;

    @Schema(description = "关联订单")
    private String orderId;

    @Schema(description = "凭证类型")
    private String credentialType;

    @Schema(description = "可通行/适用区域 JSON")
    private String zones;

    @Schema(description = "凭证失效时间")
    private String validTo;

    @Schema(description = "一次性凭证是否已核销")
    private Boolean consumed;

    @Schema(description = "无效原因（expired/revoked/reused/wrong_gate），有效为空")
    private String reason;
}
