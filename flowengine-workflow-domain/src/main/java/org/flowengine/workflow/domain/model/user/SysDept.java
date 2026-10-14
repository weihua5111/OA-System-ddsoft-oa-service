package org.flowengine.workflow.domain.model.user;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 系统部门领域模型（防腐层视角，对应 sys_dept 表只读子集）。
 * <p>
 * 字段与 {@code SysDeptPO} 逐字同名同序，不做任何改名（含 deputyLeader / clerk 这两个
 * 20260806 才加列的扩展字段）。
 * <p>
 * 与 {@link SysUser}（sys_user）不是同一张表：{@code SysDept} 一行 = 一个部门节点，
 * 支撑部门树的父子关系（{@code parentId}）构建。
 *
 * @author chenweihua
 * @date 2026-10-14
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SysDept {

    /** 部门ID */
    private Long deptId;

    /** 父部门ID */
    private Long parentId;

    /** 部门名称 */
    private String deptName;

    /** 部门负责人用户ID */
    private Long leader;

    /** 部门副负责人用户ID —— 20260806 新增 */
    private Long deputyLeader;

    /** 部门文员（办事员）用户ID —— 20260806 新增 */
    private Long clerk;

    /** 部门状态: 0-正常, 1-停用 */
    private String status;

    /** 删除标志: 0-正常, 1-已删除 */
    private String delFlag;
}