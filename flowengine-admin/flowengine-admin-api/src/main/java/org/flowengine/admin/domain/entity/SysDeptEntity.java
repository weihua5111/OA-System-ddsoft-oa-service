package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统部门Domain实体
 * 参照oa-jees… Office实体，保留核心字段
 */
@Data
@TableName("sys_dept")
public class SysDeptEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("dept_id")
    private Long deptId;

    /** 父部门ID */
    private Long parentId;

    /** 父部门ID列表 */
    private String ancestors;

    /** 部门名称 */
    private String deptName;

    /** 显示顺序 */
    private Integer orderNum;

    /** 负责人员 */
    private String leader;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 部门状态（0=正常，1=停用） */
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

    // ==================== 扩展字段（来自oa-jees… Office实体） ====================

    /** 归属区域ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Long areaId;

    /** 部门编码 */
    private String deptCode;

    /** 部门类型（1=公司，2=部门，3=小组） */
    @com.baomidou.mybatisplus.annotation.TableField("dept_category")
    private String deptType;

    /** 部门等级（1=一级，2=二级，3=三级，4=四级） */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String deptGrade;

    /** 联系地址 */
    private String address;

    /** 邮政编码 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String zipCode;

    /** 传真 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String fax;

    /** 是否可用（Y=可用，N=不可用） */
    @com.baomidou.mybatisplus.annotation.TableField("is_enable")
    private String useable;

    /** 主负责人用户ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Long primaryPersonId;

    /** 主负责人姓名 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String primaryPersonName;

    /** 副负责人用户ID */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Long deputyPersonId;

    /** 副负责人姓名 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String deputyPersonName;

    /** 部门收文人 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String receiver;

    /** 是否党员部门 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String isPartyDept;

    /** 部门副标题 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String copyTitle;

    /** 组织代码 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String organizationCode;

    /** 微信数字唯一编号 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer weChatNumCode;

    /** 子部门列表 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private List<SysDeptEntity> children;

    /** 是否有子部门 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Boolean hasChildren;

    /** 用户数量 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer userCount;

    // ==================== 部门类型常量 ====================
    public static final String DEPT_TYPE_COMPANY = "1";   // 公司
    public static final String DEPT_TYPE_OFFICE = "2";     // 部门
    public static final String DEPT_TYPE_GROUP = "3";     // 小组

    // ==================== 部门状态常量 ====================
    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
}
