package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 候补条目出参。
 * 20261007-chenweihua：seq 是队列位次，前端展示「您前面还有 N 位」，
 * 因此必须返回「当前队列里还在排队的人数」而不是原始序号——
 * 序号会因前面的人转成订单而留下空洞（1、4、7），直接显示会让用户以为有人插队。
 */
@Data
@Schema(description = "候补条目")
public class WaitingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "候补主键")
    private String id;

    @Schema(description = "时段主键")
    private String slotId;

    @Schema(description = "资源主键")
    private String resourceId;

    @Schema(description = "队列序号")
    private Integer seq;

    @Schema(description = "前面还在排队的人数")
    private Integer aheadCount;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "递补确认截止时间")
    private LocalDateTime offerExpireTime;

    @Schema(description = "递补成功后生成的订单主键")
    private String orderId;
}
