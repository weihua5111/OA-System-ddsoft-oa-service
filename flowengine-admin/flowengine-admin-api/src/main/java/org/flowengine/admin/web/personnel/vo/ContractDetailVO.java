package org.flowengine.admin.web.personnel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 合同详情响应 VO（包含倒计时信息）
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "合同详情响应")
public class ContractDetailVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "合同基本信息")
    private ContractBaseInfo baseInfo;

    @Schema(description = "合同倒计时信息")
    private ContractCountdown countdown;

    @Schema(description = "员工基本信息")
    private EmployeeBaseInfo employeeInfo;

    @Data
    public static class ContractBaseInfo {
        @Schema(description = "合同ID")
        private String id;

        @Schema(description = "合同编号")
        private String contractNo;

        @Schema(description = "合同名称")
        private String contractName;

        @Schema(description = "合同类型")
        private String contractType;

        @Schema(description = "合同开始日期")
        private String startDate;

        @Schema(description = "合同结束日期")
        private String endDate;

        @Schema(description = "合同年限")
        private java.math.BigDecimal contractYears;

        @Schema(description = "试用期月数")
        private Integer probationMonths;

        @Schema(description = "试用期工资")
        private java.math.BigDecimal probationSalary;

        @Schema(description = "正式工资")
        private java.math.BigDecimal formalSalary;

        @Schema(description = "合同金额")
        private java.math.BigDecimal contractAmount;

        @Schema(description = "状态")
        private String status;

        @Schema(description = "签署时间")
        private String signTime;

        @Schema(description = "签署人")
        private String signByName;

        @Schema(description = "终止时间")
        private String terminateDate;

        @Schema(description = "终止原因")
        private String terminateReason;

        @Schema(description = "终止人")
        private String terminateByName;

        @Schema(description = "附件URL")
        private String attachmentUrl;

        @Schema(description = "附件名称")
        private String attachmentName;
    }

    @Data
    public static class ContractCountdown {
        @Schema(description = "剩余天数")
        private Integer daysRemaining = 0;

        @Schema(description = "剩余小时数")
        private Integer hoursRemaining = 0;

        @Schema(description = "是否已过期")
        private Boolean isExpired = false;

        @Schema(description = "是否即将过期（30天内）")
        private Boolean isWarning = false;

        @Schema(description = "预警天数")
        private Integer warningDays = 30;

        @Schema(description = "试用期剩余天数")
        private Integer probationDaysRemaining = 0;

        @Schema(description = "试用期是否到期")
        private Boolean probationExpired = false;
    }

    @Data
    public static class EmployeeBaseInfo {
        @Schema(description = "员工ID")
        private String employeeId;

        @Schema(description = "员工姓名")
        private String employeeName;

        @Schema(description = "工号")
        private String employeeNo;

        @Schema(description = "部门名称")
        private String departmentName;

        @Schema(description = "岗位")
        private String postName;

        @Schema(description = "手机号")
        private String phone;

        @Schema(description = "入职日期")
        private String entryDate;
    }
}
