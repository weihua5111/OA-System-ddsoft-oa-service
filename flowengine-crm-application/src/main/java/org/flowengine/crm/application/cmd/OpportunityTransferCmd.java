package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 商机转移命令对象。
 * 20261026-chenweihua：转移是一次「换负责人」的动作，入参必须能表达「转给谁、转到哪个部门、为什么转」。
 *
 * <p><b>deptName 当前无处落地</b>：fe_crm_opportunity 只有 dept_id 没有 dept_name，
 * 部门名要去 sys_dept 查，而转移场景不需要展示部门全称。
 * 该字段先按契约保留入参，不做落库，避免为一个用不到的冗余名去跨域查部门表。
 */
@Data
public class OpportunityTransferCmd {

    /** 新的负责人 */
    private Long ownerId;

    /** 新的负责人姓名（冗余列） */
    private String ownerName;

    /** 新的归属部门 */
    private Long deptId;

    /** 新的归属部门名称（当前无处落地，见类注释） */
    private String deptName;

    /** 转移原因 */
    private String reason;
}
