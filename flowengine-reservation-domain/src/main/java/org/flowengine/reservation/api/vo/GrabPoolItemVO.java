package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 抢单池条目出参。
 * 20261007-chenweihua：字段与前端 {@code Api.Reservation.GrabPoolItem} 对应。
 * remainSec 由后端算而不是让前端拿 grabDeadline 自己减当前时间：
 * 前端时钟可能不准（用户手动改过系统时间），倒计时会显示成负数或几小时，
 * 而用户会据此判断「还来得及吗」。
 */
@Data
@Schema(description = "抢单池条目")
public class GrabPoolItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "订单主键")
    private String orderId;

    @Schema(description = "单号")
    private String orderNo;

    @Schema(description = "服务名")
    private String serviceName;

    @Schema(description = "服务时间")
    private LocalDateTime slotTime;

    @Schema(description = "抢单截止时间")
    private LocalDateTime grabDeadline;

    @Schema(description = "剩余秒数")
    private Long remainSec;
}
