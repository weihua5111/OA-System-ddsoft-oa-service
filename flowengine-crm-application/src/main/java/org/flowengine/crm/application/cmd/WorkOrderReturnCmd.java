package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 工单退回入参（契约 §4.5 POST /crm/work-order/{id}/return）。
 * 20261026-chenweihua：退回原因单独成对象 —— 它会被写进 remark 列，
 * 与普通编辑的 remark 是同一条通道，分开定义能避免语义混淆。
 */
@Data
public class WorkOrderReturnCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 退回原因 */
    private String remark;
}
