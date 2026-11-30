package org.flowengine.workflow.infrastructure.sys.persistence;

import lombok.Data;

/**
 * 部门扩展字段 PO —— 20260806 新增。
 * 仅用于 {@link org.flowengine.workflow.infrastructure.sys.mapper.SysDeptExtendMapper}
 * 显式 SELECT 字段映射，不与 Dromara SysDept/SysDeptVo 冲突。
 *
 * <p>字段对应 sys_dept 表的 (dept_id, leader, deputy_leader, clerk)。
 *
 */
@Data
public class SysDeptExtendPO {
    private Long deptId;
    private Long leader;
    /** 库内实际列为 varchar（形如 "[3]"），按 Long 映射会直接抛类型转换异常 */
    private String deputyLeader;
    private String clerk;
}
