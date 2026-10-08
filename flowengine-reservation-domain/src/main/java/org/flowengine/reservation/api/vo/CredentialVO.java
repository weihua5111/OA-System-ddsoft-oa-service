package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 凭证出参。
 * 20261007-chenweihua：P0 §1.4 冻结字段——含 qrUrl/qrExpireAt/status/validFrom/validTo。
 * 字段名与前端 {@code Api.Reservation.Credential} 逐字段对应，勿改命名。
 */
@Data
@Schema(description = "数字凭证")
public class CredentialVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关联订单（字符串防雪花精度丢失）")
    private String orderId;

    @Schema(description = "visitor_pass / registration_ticket / service_voucher")
    private String credentialType;

    @Schema(description = "dynamic / static_inline")
    private String qrMode;

    @Schema(description = "动态二维码 URL 或静态内容")
    private String qrUrl;

    @Schema(description = "静态可撤销令牌（核销码场景前端展示用）")
    private String qrToken;

    @Schema(description = "动态码失效时间")
    private String qrExpireAt;

    @Schema(description = "动态码建议刷新周期（秒）")
    private Integer dynamicRefreshSec;

    @Schema(description = "生效时间")
    private String validFrom;

    @Schema(description = "失效时间")
    private String validTo;

    @Schema(description = "issued / active / used / revoked / expired")
    private String status;
}
