package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 叫号票出参。
 * 20261007-chenweihua：大屏与取号页共用。
 * statusLabel 由后端按 status_labels_snapshot 给出中文，
 * 大屏不联查门户配置，避免配置变更时全屏闪烁变词。
 */
@Data
@Schema(description = "排队叫号票")
public class QueueTicketVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "叫号票主键")
    private String id;

    @Schema(description = "票号")
    private String ticketNo;

    @Schema(description = "订单主键")
    private String orderId;

    @Schema(description = "队列类型")
    private String queueType;

    @Schema(description = "窗口主键")
    private String windowId;

    @Schema(description = "被叫次数")
    private Integer callCount;

    @Schema(description = "状态码")
    private String status;

    @Schema(description = "状态中文名")
    private String statusLabel;

    @Schema(description = "取号时间")
    private LocalDateTime createTime;
}
