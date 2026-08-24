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
 * 人员合同实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_personnel_contract")
public class PersonnelContractPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 员工ID */
    private String employeeId;

    /** 员工姓名 */
    private String employeeName;

    /** 部门ID */
    private Long departmentId;

    /** 部门名称 */
    private String departmentName;

    /** 工号 */
    private String employeeNo;

    /** 手机号 */
    private String phone;

    /** 合同编号 */
    private String contractNo;

    /** 合同类型: 1-固定期限 2-无固定期限 3-以完成一定工作为期限 */
    private String contractType;

    /** 合同名称 */
    private String contractName;

    /** 合同开始日期 */
    private LocalDate startDate;

    /** 合同结束日期 */
    private LocalDate endDate;

    /** 合同年限 */
    private BigDecimal contractYears;

    /** 试用期月数 */
    private Integer probationMonths;

    /** 试用期工资 */
    private BigDecimal probationSalary;

    /** 正式工资 */
    private BigDecimal formalSalary;

    /** 合同金额 */
    private BigDecimal contractAmount;

    /** 签订日期 */
    private LocalDate signDate;

    /** 签订地点 */
    private String signPlace;

    /** 合同附件URL */
    private String attachmentUrl;

    /** 附件文件名 */
    private String attachmentName;

    /** 状态: 0-草稿 1-待签署 2-已签署 3-执行中 4-已到期 5-已终止 */
    private String status;

    /** 签署时间 */
    private LocalDateTime signTime;

    /** 签署人ID */
    private String signBy;

    /** 签署人姓名 */
    private String signByName;

    /** 终止日期 */
    private LocalDate terminateDate;

    /** 终止原因 */
    private String terminateReason;

    /** 终止人ID */
    private String terminateBy;

    /** 终止人姓名 */
    private String terminateByName;

    /** 备注 */
    private String remark;

    /** 排序号 */
    private Integer sortOrder;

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

    // ==================== 常量 ====================
    public static final String TYPE_FIXED = "1";
    public static final String TYPE_UNLIMITED = "2";
    public static final String TYPE_PROJECT = "3";

    public static final String STATUS_DRAFT = "0";
    public static final String STATUS_PENDING = "1";
    public static final String STATUS_SIGNED = "2";
    public static final String STATUS_EXECUTING = "3";
    public static final String STATUS_EXPIRED = "4";
    public static final String STATUS_TERMINATED = "5";
}
