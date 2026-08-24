package org.flowengine.admin.domain.model.personnel.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 工资明细实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("oa_wage_item")
public class WageItemPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 工资单ID */
    private String wageId;

    /** 员工ID */
    private String employeeId;

    /** 员工昵称 */
    private String personnelName;

    /** 手机号*/
    private String phone;

    /** 部门ID */
    private Long departmentId;

    /** 部门名称 */
    private String departmentName;

    /** 年*/
    private Integer year;

    /** 月*/
    private Integer month;

    // ==================== 应发项目 ====================
    /** 基本工资 */
    private BigDecimal basePay = BigDecimal.ZERO;

    /** 绩效工资 */
    private BigDecimal meritPay = BigDecimal.ZERO;

    /** 奖金 */
    private BigDecimal bonus = BigDecimal.ZERO;

    /** 加班费*/
    private BigDecimal overtimePay = BigDecimal.ZERO;

    /** 餐补 */
    private BigDecimal mealAllowance = BigDecimal.ZERO;

    /** 交通补贴*/
    private BigDecimal trafficAllowance = BigDecimal.ZERO;

    /** 通讯补贴 */
    private BigDecimal communicationAllowance = BigDecimal.ZERO;

    /** 岗位补贴 */
    private BigDecimal positionAllowance = BigDecimal.ZERO;

    /** 全勤奖*/
    private BigDecimal fullAttendanceAllowance = BigDecimal.ZERO;

    /** 其他应发 */
    private BigDecimal otherAllowance = BigDecimal.ZERO;

    // ==================== 应扣项目 ====================
    /** 出勤天数 */
    private BigDecimal attendanceDays = BigDecimal.ZERO;

    /** 迟到扣款 */
    private BigDecimal lateDeduction = BigDecimal.ZERO;

    /** 旷工扣款 */
    private BigDecimal absenceDeduction = BigDecimal.ZERO;

    /** 处罚 */
    private BigDecimal punishment = BigDecimal.ZERO;

    /** 出勤扣款 */
    private BigDecimal absenceDeduct = BigDecimal.ZERO;

    /** 社保扣款 */
    private BigDecimal socialSecurity = BigDecimal.ZERO;

    /** 公积金扣款*/
    private BigDecimal providentFund = BigDecimal.ZERO;

    /** 个税 */
    private BigDecimal individualTax = BigDecimal.ZERO;

    /** 其他扣款 */
    private BigDecimal otherDeduction = BigDecimal.ZERO;

    // ==================== 实发 ====================
    /** 应发合计 */
    private BigDecimal netPay = BigDecimal.ZERO;

    /** 实发工资 */
    private BigDecimal realPay = BigDecimal.ZERO;

    /** 状态?*/
    private String status = "0";

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    public static final String STATUS_DRAFT = "0";
    public static final String STATUS_PUBLISHED = "1";

    // 计算属性方法
    public BigDecimal getBaseSalary() { return basePay; }
    public BigDecimal getPostSalary() { return meritPay; }
    public BigDecimal getAllowance() {
        return (mealAllowance != null ? mealAllowance : BigDecimal.ZERO)
            .add(trafficAllowance != null ? trafficAllowance : BigDecimal.ZERO)
            .add(communicationAllowance != null ? communicationAllowance : BigDecimal.ZERO)
            .add(positionAllowance != null ? positionAllowance : BigDecimal.ZERO)
            .add(fullAttendanceAllowance != null ? fullAttendanceAllowance : BigDecimal.ZERO)
            .add(otherAllowance != null ? otherAllowance : BigDecimal.ZERO);
    }
    public BigDecimal getDeduction() {
        return (lateDeduction != null ? lateDeduction : BigDecimal.ZERO)
            .add(absenceDeduction != null ? absenceDeduction : BigDecimal.ZERO)
            .add(absenceDeduct != null ? absenceDeduct : BigDecimal.ZERO)
            .add(punishment != null ? punishment : BigDecimal.ZERO)
            .add(socialSecurity != null ? socialSecurity : BigDecimal.ZERO)
            .add(providentFund != null ? providentFund : BigDecimal.ZERO)
            .add(individualTax != null ? individualTax : BigDecimal.ZERO)
            .add(otherDeduction != null ? otherDeduction : BigDecimal.ZERO);
    }
    public BigDecimal getTax() { return individualTax; }
    public BigDecimal getHousingFund() { return providentFund; }
    public BigDecimal getNetSalary() { return netPay; }
    public String getEmployeeName() { return personnelName; }
}
