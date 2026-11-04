package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 合同收付款记录实体（前端 {@code PaymentRecord}）
 *
 * <p>20261104-chenweihua 与 {@link SysContractPlan} 分表不合并：plan 是「应收/应付哪几期」，
 * record 是「实际到账/付出的流水」，一期计划可能分几次付清，维度不同硬塞一张表
 * 要么丢流水要么丢批次。</p>
 */
@Data
@Accessors(chain = true)
@TableName("sys_contract_payment_record")
public class SysContractPaymentRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long contractId;

    /** 关联的付款计划批次，手工补录的流水可以为空 */
    private Long planId;

    private BigDecimal amount;

    /** 实际收付时间：前端须传 yyyy-MM-dd HH:mm:ss，与全局 Jackson 的 LocalDateTime 格式一致 */
    private LocalDateTime paymentTime;

    private String paymentMethod;
    private String payer;
    private String payee;
    private String remarks;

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
