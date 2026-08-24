package org.flowengine.admin.domain.model.personnel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工档案实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("oa_employee")
public class EmployeePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    // ==================== 关联用户 ====================
    private Long userId;

    // ==================== 基本信息 ====================
    /** 昵称 */
    private String personnelName;

    /** 登录账号 */
    private String loginName;

    /** 手机号 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 性别: 0-未知 1-男 2-女 */
    private String gender;

    /** 民族 */
    private String nation;

    /** 出生日期 */
    private LocalDate birthday;

    /** 身份证号 */
    private String idCard;

    /** 籍贯 */
    private String nativePlace;

    /** 婚姻状态 0-未婚 1-已婚 2-离婚 3-丧偶 */
    private String maritalStatus;

    /** 政治面貌 */
    private String politicalStatus;

    // ==================== 继续教育信息 ====================
    /** 学历 */
    private String education;

    /** 毕业院校 */
    private String graduateSchool;

    /** 专业 */
    private String major;

    // ==================== 工作信息 ====================
    /** 工号 */
    private String no;

    /** 部门ID */
    private Long departmentId;

    /** 部门名称 */
    private String departmentName;

    /** 岗位名称 */
    private String postName;

    /** 岗位级别 */
    private String postLevel;

    /** 入职日期 */
    private LocalDate entryDate;

    /** 在职状态 0-离职 1-在职 2-停薪 3-离退 4-实习 */
    private String onJobStatus;

    /** 用户类型: 1-正式 2-临时 3-外包 4-外派 */
    private String userType;

    /** 用户角色 */
    private String userRole;

    // ==================== 合同/薪资信息 ====================
    /** 合同类型 */
    private String contractType;

    /** 合同开始日期 */
    private LocalDate contractStart;

    /** 合同结束日期 */
    private LocalDate contractEnd;

    /** 薪资 */
    private BigDecimal salary;

    // ==================== 其他 ====================
    /** 头像URL */
    private String avatarUrl;

    /** 排序号 */
    private Integer sortOrder;

    /** 是否允许登录: 0-否 1-是 */
    private String allowLogin;

    /** 状态: 1-正常 0-禁用 */
    private String status;

    // ==================== 审计字段 ====================
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除 1-已删除 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;

    // ==================== 常量 ====================
    public static final String GENDER_UNKNOWN = "0";
    public static final String GENDER_MALE = "1";
    public static final String GENDER_FEMALE = "2";

    public static final String MARITAL_SINGLE = "0";
    public static final String MARITAL_MARRIED = "1";
    public static final String MARITAL_DIVORCED = "2";
    public static final String MARITAL_WIDOWED = "3";

    public static final String JOB_STATUS_LEAVE = "0";
    public static final String JOB_STATUS_ON_JOB = "1";
    public static final String JOB_STATUS_SUSPENDED = "2";
    public static final String JOB_STATUS_PART_TIME = "3";
    public static final String JOB_STATUS_INTERN = "4";

    public static final String USER_TYPE_FORMAL = "1";
    public static final String USER_TYPE_TEMPORARY = "2";
    public static final String USER_TYPE_EXTERNAL = "3";
    public static final String USER_TYPE_OUTSOURCING = "4";

    public static final String ALLOW_LOGIN_NO = "0";
    public static final String ALLOW_LOGIN_YES = "1";
}
