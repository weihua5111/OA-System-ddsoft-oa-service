package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 人员工资实体
 * 参考oa-jees… personnel模块
 */
@Data
@Accessors(chain = true)
@TableName("sys_personnel")
public class SysPersonnel implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 工资名称 */
    private String personnelName;

    /** 年份 */
    private String year;

    /** 月份 */
    private String month;

    /** 员工姓名 */
    private String name;

    /** 手机号码 */
    private String phone;

    /** 部门 */
    private String department;

    /** 实际出勤天数 */
    private Double attendance;

    /** 基本工资 */
    private BigDecimal basePay;

    /** 绩效工资 */
    private BigDecimal meritPay;

    /** 奖金 */
    private BigDecimal bonus;

    /** 处罚 */
    private BigDecimal punishment;

    /** 考勤扣款 */
    private BigDecimal attendancePunishment;

    /** 餐补贴 */
    private BigDecimal mealTonic;

    /** 交通补贴 */
    private BigDecimal subsidy;

    /** 提成 */
    private BigDecimal commission;

    /** 报销 */
    private BigDecimal expense;

    /** 其他扣款 */
    private BigDecimal otherDeduction;

    /** 其他 */
    private BigDecimal other;

    /** 社保 */
    private BigDecimal socialSecurity;

    /** 住房公积金 */
    private BigDecimal accumulation;

    /** 个人所得税 */
    private BigDecimal personalTax;

    /** 实发工资 */
    private BigDecimal total;

    /** 发布状态：0-未发布，1-已发布 */
    private String state;

    /** 可编辑状态 */
    private String status;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志：0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    /** 备注 */
    private String remark;

    // ==================== 常量定义 ====================

    /** 状态：未发布 */
    public static final String STATE_UNPUBLISHED = "0";

    /** 状态：已发布 */
    public static final String STATE_PUBLISHED = "1";
}

