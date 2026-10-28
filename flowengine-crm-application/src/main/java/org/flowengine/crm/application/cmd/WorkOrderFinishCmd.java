package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 工单完结入参（契约 §4.5 POST /crm/work-order/{id}/finish）。
 * 20261026-chenweihua：单独一个命令对象而不是复用 WorkOrderCmd ——
 * 复用会把 title / customerId 等与完结无关的字段一起暴露成可写，
 * 调用方误传就会覆盖工单正文。
 */
@Data
public class WorkOrderFinishCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 处理结果 */
    private String result;
}
