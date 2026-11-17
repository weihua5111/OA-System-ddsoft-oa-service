package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * fe_partner_incentive_accrual 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：calc_time 为 varchar(10) 文本列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_incentive_accrual")
public class FePartnerIncentiveAccrualPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long policyId;
    private Long partnerId;
    private String period;
    private BigDecimal baseAmount;
    private BigDecimal accrualAmount;
    private String payoutStatus;
    private String payoutType;
    private String calcTime;
    private String hitNote;
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
    private String remark;
    private String delFlag;
    @Version
    private Integer version;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
