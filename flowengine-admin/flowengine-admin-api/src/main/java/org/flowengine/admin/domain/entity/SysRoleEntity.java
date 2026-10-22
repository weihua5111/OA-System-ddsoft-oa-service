package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统角色Domain实体
 * 参照oa-jees… Role实体，保留核心字段
 */
@Data
@TableName("sys_role")
public class SysRoleEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("role_id")
    private Long roleId;

    /** 角色名称 */
    private String roleName;

    /** 角色权限字符 */
    private String roleKey;

    /** 角色排序 */
    private Integer roleSort;

    /** 数据范围（1=所有数据，2=本部门及以下，3=本部门，4=仅本人，5=自定义） */
    private String dataScope;

    /** 菜单树选择权限是否关联显示（0=父子不关联，1=父子关联） */
    private String menuCheckStrictly;

    /** 部门树选择权限是否关联显示（0=父子不关联，1=父子关联） */
    private String deptCheckStrictly;

    /** 角色状态（0=正常，1=停用） */
    private String status;

    /** 删除标志（0=存在，1=删除） */
    private String delFlag;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间*/
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    // ==================== 扩展字段（来自oa-jees… Role实体） ====================

    /** 归属机构ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Long officeId;

    /** 归属机构名称 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String officeName;

    /** 角色英文名称 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String roleEnname;

    /** 角色类型 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String roleType;

    /** 是否系统数据（Y=是，N=否） */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String sysData;

    /** 是否可用（Y=可用，N=不可用） */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String useable;

    /** 角色拥有的菜单ID列表 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private List<Long> menuIds;

    /** 角色拥有的部门ID列表 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private List<Long> deptIds;

    // ==================== 数据范围常量 ====================
    public static final String DATA_SCOPE_ALL = "1";
    public static final String DATA_SCOPE_DEPT_AND_CHILD = "2";
    public static final String DATA_SCOPE_DEPT = "3";
    public static final String DATA_SCOPE_SELF = "4";
    public static final String DATA_SCOPE_CUSTOM = "5";
}
