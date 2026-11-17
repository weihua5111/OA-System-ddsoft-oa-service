package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 重开服务工单入参（契约 05 卷 §5.4 POST /partner/service/ticket/{id}/reopen）。
 * 20261116-chenweihua：守卫序 状态=closed → 原因必填；重开清空 resolvedAt/closedAt、
 * 保留 resolution 供追溯；路径 id 由 Controller 回填。
 */
@Data
public class PartnerServiceTicketReopenCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单 id（路径回填） */
    private Long id;
    /** 重开原因（必填） */
    private String reason;
}