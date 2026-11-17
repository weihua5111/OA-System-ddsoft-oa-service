package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户待办投影（契约 06 卷 §6.6，identity 族 PendingTodo 形状）。
 * 20261117-chenweihua：视图形状不建表，由采购域真实待办状态派生（见 ProcurementTodoSupport）；
 * status 仅 open/done；role/partyId 用于服务端按身份过滤。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class PendingTodo {

    private String id;
    private String role;
    private String partyId;
    private String type;
    private String title;
    private String dueAt;
    private String status = "open";
    private String link;
}