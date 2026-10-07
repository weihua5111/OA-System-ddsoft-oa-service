package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 外部人员订单查询出参（免登）。
 * 20261007-chenweihua：字段与前端 {@code Api.Reservation.ExternalOrder} 对应。
 *
 * <p>刻意只返回「查得到自己的单」所需的字段，不含部门、派单人、内部备注等内部信息——
 * 免登接口没有登录态可依据做权限裁剪，只能靠「返回字段本身就不含内部信息」来保证不越权。
 */
@Data
@Schema(description = "外部人员订单")
public class ExternalOrderVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "订单主键")
    private String id;

    @Schema(description = "单号")
    private String orderNo;

    @Schema(description = "业务形态")
    private String bizForm;

    @Schema(description = "状态码")
    private String status;

    @Schema(description = "服务名")
    private String serviceName;

    @Schema(description = "服务时间")
    private LocalDateTime slotTime;

    @Schema(description = "凭证信息")
    private Map<String, Object> credential;
}
