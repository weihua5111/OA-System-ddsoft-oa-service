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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * fe_partner_price_rebate_policy 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：实体 start/end 映射 policy_start/policy_end 列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_price_rebate_policy")
public class FePartnerPriceRebatePolicyPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String name;
    private String type;
    private BigDecimal rate;
    private String base;
    private LocalDate policyStart;
    private LocalDate policyEnd;
    private String status;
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