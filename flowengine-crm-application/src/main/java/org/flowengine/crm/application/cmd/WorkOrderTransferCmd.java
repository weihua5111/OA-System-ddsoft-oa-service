package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 工单转办入参（契约 §4.5 POST /crm/work-order/{id}/transfer）。
 * 20261026-chenweihua：handlerName 冗余随转办一起落库 ——
 * 工单列表要显示「谁在处理」，每次回查用户表就是 N+1。
 */
@Data
public class WorkOrderTransferCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 新的处理人 */
    private Long handlerId;

    private String handlerName;

    /** 转办备注 */
    private String remark;
}
