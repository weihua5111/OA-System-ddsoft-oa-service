package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 受理服务工单入参（契约 05 卷 §5.4 POST /partner/service/ticket/{id}/respond）。
 * 20261116-chenweihua：守卫序 状态=open → 处理人必填；路径 id 由 Controller 回填。
 */
@Data
public class PartnerServiceTicketRespondCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 工单 id（路径回填） */
    private Long id;
    /** 处理人（必填，责任到人才能追溯） */
    private String assignee;
}