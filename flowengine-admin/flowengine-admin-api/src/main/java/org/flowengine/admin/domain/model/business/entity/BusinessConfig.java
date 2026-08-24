package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 个人设置 - 业务配置实体（工资/合同/人事/实习）
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_business_config")
public class BusinessConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 业务类型 ====================
    /** 配置类型，wage-工资，contract-合同，person-人事，intern-实习 */
    private String configType;

    /** 配置名称 */
    private String configName;

    // ==================== 时间相关 ====================
    /** 年份 */
    private String year;

    /** 月份 */
    private String month;

    /** 合同开始时间 */
    private LocalDateTime startTime;

    /** 合同结束时间 */
    private LocalDateTime endTime;

    /** 入职时间 */
    private LocalDateTime entryTime;

    // ==================== 人员信息 ====================
    /** 人员名称 */
    private String personnelName;

    /** 手机号码 */
    private String phone;

    /** 部门 */
    private String department;

    /** 岗位 */
    private String post;

    // ==================== 工资相关 ====================
    /** 基本工资 */
    private BigDecimal basePay;

    /** 绩效工资 */
    private BigDecimal meritPay;

    /** 奖金 */
    private BigDecimal bonus;

    /** 罚款 */
    private BigDecimal punishment;

    /** 餐补 */
    private BigDecimal mealSubsidy;

    /** 交通补贴 */
    private BigDecimal transportSubsidy;

    /** 提成 */
    private BigDecimal commission;

    /** 社保 */
    private BigDecimal socialSecurity;

    /** 个人所得税 */
    private BigDecimal personalTax;

    /** 公积金 */
    private BigDecimal accumulationFund;

    /** 应发工资 */
    private BigDecimal totalSalary;

    // ==================== 合同相关 ====================
    /** 合同标题 */
    private String contractTitle;

    /** 合同类型 */
    private String contractType;

    /** 合同年限 */
    private Integer numberOfYears;

    /** 试用期（月） */
    private Integer probationTime;

    /** 附件URL */
    private String fileUrl;

    // ==================== 状态 ====================
    /** 状态：0-未发布，1-已发布 */
    private String state;

    /** 可编辑状态 */
    private String status;

    // ==================== 通用字段 ====================
    /** 排序 */
    private Integer sort;

    /** 内容/备注 */
    private String content;

    /** 备注 */
    private String remark;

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

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final String CONFIG_TYPE_WAGE = "wage";
    public static final String CONFIG_TYPE_CONTRACT = "contract";
    public static final String CONFIG_TYPE_PERSON = "person";
    public static final String CONFIG_TYPE_INTERN = "intern";

    public static final String STATE_UNPUBLISHED = "0";
    public static final String STATE_PUBLISHED = "1";

    // ==================== 业务方法 ====================
    /**
     * 计算应发工资
     */
    public void calculateTotalSalary() {
        BigDecimal base = this.basePay != null ? this.basePay : BigDecimal.ZERO;
        BigDecimal merit = this.meritPay != null ? this.meritPay : BigDecimal.ZERO;
        BigDecimal bonusVal = this.bonus != null ? this.bonus : BigDecimal.ZERO;
        BigDecimal punish = this.punishment != null ? this.punishment : BigDecimal.ZERO;
        BigDecimal meal = this.mealSubsidy != null ? this.mealSubsidy : BigDecimal.ZERO;
        BigDecimal transport = this.transportSubsidy != null ? this.transportSubsidy : BigDecimal.ZERO;
        BigDecimal comm = this.commission != null ? this.commission : BigDecimal.ZERO;
        BigDecimal social = this.socialSecurity != null ? this.socialSecurity : BigDecimal.ZERO;
        BigDecimal tax = this.personalTax != null ? this.personalTax : BigDecimal.ZERO;
        BigDecimal accum = this.accumulationFund != null ? this.accumulationFund : BigDecimal.ZERO;

        this.totalSalary = base.add(merit).add(bonusVal).subtract(punish)
                .add(meal).add(transport).add(comm)
                .subtract(social).subtract(tax).subtract(accum);
    }
}

