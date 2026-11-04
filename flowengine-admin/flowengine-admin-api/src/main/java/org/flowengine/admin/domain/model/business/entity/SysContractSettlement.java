package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 合同结算实体（前端 {@code ContractSettlementItem}）
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_settlement")
public class SysContractSettlement implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_APPROVED = "approved";
    public static final String STATUS_COMPLETED = "completed";

    /** 结算类型：最终结算 */
    public static final String TYPE_FINAL = "final";

    /** 结算类型：部分结算 */
    public static final String TYPE_PARTIAL = "partial";

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;
    private String settlementNo;

    /** final-最终结算，partial-部分结算 */
    private String settlementType;

    private BigDecimal amount;
    private BigDecimal taxAmount;
    private BigDecimal taxRate;
    private LocalDate settlementDate;
    private String settlementMethod;

    /** 结算依据 */
    private String basis;

    /** draft/pending/approved/rejected/completed/cancelled */
    private String status;

    private Long applicantId;
    private String applicantName;
    private LocalDateTime applyTime;

    @TableField(exist = false)
    private String statusName;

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
}
