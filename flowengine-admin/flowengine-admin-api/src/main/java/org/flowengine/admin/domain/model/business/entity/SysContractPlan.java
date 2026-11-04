package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同收款/付款计划实体
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_plan")
public class SysContractPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;
    private Integer batchNo;
    private Integer sequenceNo;
    private BigDecimal ratio;
    private BigDecimal amount;

    /**
     * 支付条件：列名 condition 在 PostgreSQL 实测可直接作裸列名，无需引号，
     * 因此沿用 MyBatis-Plus 的驼峰自动映射，不加 @TableField。
     */
    private String condition;

    private String paymentMethod;
    private String acceptanceStandard;
    private String settlementMethod;
    private String accountPeriod;

    /** 计划付款日期：前端日期控件以 yyyy-MM-dd 纯日期往返，用 LocalDate 才不会带上时间部分 */
    private LocalDate taskTime;

    private String reminder;
    private String remarks;
    private String status;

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

    private String remark;

    public static final String STATUS_UNPAID = "0";
    public static final String STATUS_PARTIAL = "1";
    public static final String STATUS_PAID = "2";
}
