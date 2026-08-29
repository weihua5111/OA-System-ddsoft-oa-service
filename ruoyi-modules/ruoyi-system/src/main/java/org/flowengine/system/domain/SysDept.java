package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.tenant.core.TenantEntity;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

/**
 * 部门表 sys_dept
 *
 * @author 陈伟华
 */

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_dept")
public class SysDept extends TenantEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 部门ID
     */
    @TableId(value = "dept_id")
    private Long deptId;

    /**
     * 父部门ID
     */
    private Long parentId;

    /**
     * 机构编码（6-8位数字）
     */
    private String deptCode;

    /**
     * 部门级别（1-10）
     */
    private Integer deptLevel;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * 部门类别编码
     */
    private String deptCategory;

    /**
     * 显示顺序
     */
    private Integer orderNum;

    /**
     * 负责人
     */
    private Long leader;

    /**
     * 部门副负责人（用户ID JSON 数组，如 [1,2,3]）
     */
    private String deputyLeader;

    /**
     * 部门文员（用户ID JSON 数组，如 [1,2,3]）
     */
    private String clerk;

    /**
     * 联系电话
     */
    private String phone;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 地址
     */
    private String address;

    /**
     * 部门状态:0正常,1停用
     */
    private String status;

    /**
     * 是否启用（0启用 1停用）
     */
    private String isEnable;

    /**
     * 是否审批（0否 1是）
     */
    private String isApprove;

    /**
     * 审批人员枚举（逗号分隔：LEADER/DEPUTY_LEADER/CLERK）
     */
    private String approvers;

    /**
     * 删除标志（0代表存在 1代表删除）
     */
    @TableLogic
    private String delFlag;

    /**
     * 祖级列表
     */
    private String ancestors;

    /**
     * 子部门
     */
    @TableField(exist = false)
    private List<SysDept> children = new ArrayList<>();

}
