package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 保证金持久化对象（fe_tender_deposit，迁移 58）。20261117-chenweihua：各 At timestamp；interest numeric(18,4)。
 * forfeit_reason 可清空 ⇒ ALWAYS。附录未列 version。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_deposit")
public class FeTenderDepositPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long registrationId;
    private String method;
    private BigDecimal amount;
    private BigDecimal capRatio;
    private LocalDateTime paidAt;
    private LocalDateTime verifiedAt;
    private LocalDateTime refundDueAt;
    private LocalDateTime refundedAt;
    private BigDecimal interest;
    private String status;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String forfeitReason;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}