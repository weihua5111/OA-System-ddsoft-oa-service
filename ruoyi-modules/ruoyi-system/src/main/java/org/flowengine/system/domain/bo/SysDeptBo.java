package org.flowengine.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.system.domain.SysDept;

/**
 * 部门业务对象 sys_dept
 *
 * @author Michelle.Chung
 */

@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = SysDept.class, reverseConvertGenerate = false)
public class SysDeptBo extends BaseEntity {

    /**
     * 部门id
     */
    private Long deptId;

    /**
     * 父部门ID
     */
    private Long parentId;

    /**
     * 机构编码（6-8 位数字）
     */
    @Size(min = 0, max = 8, message = "机构编码长度不能超过{max}个字符")
    private String deptCode;

    /**
     * 部门级别（1-10）
     */
    private Integer deptLevel;

    /**
     * 部门名称
     */
    @NotBlank(message = "部门名称不能为空")
    @Size(min = 0, max = 30, message = "部门名称长度不能超过{max}个字符")
    private String deptName;

    /**
     * 部门类别编码
     */
    @Size(min = 0, max = 100, message = "部门类别编码长度不能超过{max}个字符")
    private String deptCategory;

    /**
     * 显示顺序
     */
    @NotNull(message = "显示顺序不能为空")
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
    @Size(min = 0, max = 11, message = "联系电话长度不能超过{max}个字符")
    private String phone;

    /**
     * 邮箱
     */
    @Size(min = 0, max = 50, message = "邮箱长度不能超过{max}个字符")
    private String email;

    /**
     * 地址
     */
    @Size(min = 0, max = 255, message = "地址长度不能超过{max}个字符")
    private String address;

    /**
     * 部门状态（0正常 1停用）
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
     * 归属部门id（部门树）
     */
    private Long belongDeptId;

}
