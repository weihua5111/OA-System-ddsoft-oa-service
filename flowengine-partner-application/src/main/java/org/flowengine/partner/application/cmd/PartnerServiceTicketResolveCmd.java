package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 标记解决服务工单入参（契约 05 卷 §5.4 POST /partner/service/ticket/{id}/resolve）。
 * 20261116-chenweihua：守卫序 状态=processing/pending → 解决方案必填；路径 id 由 Controller 回填。
 */
@Data
public class PartnerServiceTicketResolveCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单 id（路径回填） */
    private Long id;
    /** 解决方案（必填，没有方案的解决无法回访） */
    private String resolution;
}