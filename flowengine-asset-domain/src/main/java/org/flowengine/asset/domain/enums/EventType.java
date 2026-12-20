package org.flowengine.asset.domain.enums;

import java.util.Arrays;

/**
 * 事件流水类型。M1 只产生建卡与编辑类事件，单据类留给 M2。
 */
public enum EventType {

    ASSET_CREATED("ASSET_CREATED"), STATUS_CHANGED("STATUS_CHANGED"),
    EDITED("EDITED"), LABEL_GENERATED("LABEL_GENERATED"),
    ATTACHMENT_ADDED("ATTACHMENT_ADDED"), ATTACHMENT_REMOVED("ATTACHMENT_REMOVED"),
    GROUP_CHANGED("GROUP_CHANGED"),
    // M2 新增：单据生效/冲销与维保触发也要在事件流水中留痕
    BILL_EFFECTED("BILL_EFFECTED"), BILL_REVERSED("BILL_REVERSED"),
    PM_TRIGGERED("PM_TRIGGERED"),
    // F0 新增：折旧过账、购置验收建卡、盘点差异回写、点检转工单、知识引用
    DEPRECIATION_POSTED("DEPRECIATION_POSTED"), ACCEPTANCE_CREATED("ACCEPTANCE_CREATED"),
    INVENTORY_WRITEBACK("INVENTORY_WRITEBACK"), INSPECTION_TO_WO("INSPECTION_TO_WO"),
    KNOWLEDGE_REFERENCED("KNOWLEDGE_REFERENCED"),
    // F1 新增：IDC 资源分配、拓扑变更，制造效能录入与定修执行，预算占用
    RACK_U_ALLOCATED("RACK_U_ALLOCATED"), RACK_U_RELEASED("RACK_U_RELEASED"),
    IPAM_ALLOCATED("IPAM_ALLOCATED"), TOPO_CHANGED("TOPO_CHANGED"),
    OEE_RECORDED("OEE_RECORDED"), PM_EXECUTED("PM_EXECUTED"),
    BUDGET_OCCUPIED("BUDGET_OCCUPIED"),
    // F1 新增：SLA 升级、CMDB 依赖变更、变更登记
    SLA_ESCALATED("SLA_ESCALATED"), CMDB_RELATION_CHANGED("CMDB_RELATION_CHANGED"),
    CHANGE_REGISTERED("CHANGE_REGISTERED");

    private final String code;

    EventType(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static boolean isValid(String value) {
        return value != null && Arrays.stream(values()).anyMatch(t -> t.code.equals(value));
    }
}
