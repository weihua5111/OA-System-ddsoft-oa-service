package org.flowengine.domain.readmodel.dept;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 部门读取模型
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class DeptReadModel {

    /** 部门ID */
    private Long deptId;

    /** 父部门ID */
    private Long parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 部门名称 */
    private String deptName;

    /** 部门类型 */
    private String deptCategory;

    /** 部门类型名称 */
    private String deptCategoryName;

    /** 显示顺序 */
    private Integer orderNum;

    /** 负责人 */
    private Long leader;

    /** 负责人名称 */
    private String leaderName;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 部门状态 */
    private String status;

    /** 部门状态名称 */
    private String statusName;

    /** 部门路径 */
    private String deptPath;

    /** 层级深度 */
    private Integer level;

    /** 子部门数量 */
    private Integer childCount;

    /** 完整名称 */
    private String fullName;

    /** 用户数量 */
    private Integer userCount;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志 */
    private Boolean delFlag;
}
