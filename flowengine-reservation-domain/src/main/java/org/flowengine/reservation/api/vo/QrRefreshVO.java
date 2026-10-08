package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 动态码刷新出参。P0 §1.4 冻结：新 dynamicToken + qrUrl + qrExpireAt。
 */
@Data
@Schema(description = "动态二维码刷新结果")
public class QrRefreshVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "新动态令牌")
    private String dynamicToken;

    @Schema(description = "新二维码 URL")
    private String qrUrl;

    @Schema(description = "失效时间")
    private String qrExpireAt;
}
