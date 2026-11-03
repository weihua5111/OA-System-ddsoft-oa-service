package org.flowengine.crm.infrastructure.sys.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 部门档案（对应宿主 {@code sys_dept} 表）的只读映射。
 *
 * <p>20261031-chenweihua（BP-05a-2）：提成页要显示员工的「所属部门」，
 * 部门名在 {@code sys_dept.dept_name} 上 —— {@code sys_user} 里虽然也有
 * {@code department_name} 字段，但实际数据里这一列是空的，不能拿它当事实源。
 */
@Data
@TableName("sys_dept")
public class SysDeptProfilePO {

    @TableId(value = "dept_id", type = IdType.INPUT)
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /**
     * 部门负责人（对应 {@code sys_dept.leader} 列，存的是 user_id）。
     *
     * <p>20261104-chenweihua（BP-04）：审批单此前<b>从来不写 current_approver_id</b> ——
     * 提交时没人知道该指派给谁，于是「谁能审批」100% 由权限码决定，
     * 任何持 {@code crm:order:approve} 的人都能批任意订单，包括自己提交的。
     *
     * <p>宿主 {@code sys_dept} 里本来就有这一列，它就是现成的审批人来源 ——
     * 不需要另造一张「审批人指派规则表」。
     */
    private Long leader;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;
}
