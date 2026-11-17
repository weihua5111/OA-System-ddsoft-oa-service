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
 * fe_partner_incentive_policy 持久化对象（仅 infrastructure 可见，契约 00 §4）。
 * 20261116-chenweihua：company 档；实体 desc 映射 policy_desc 列（避 SQL 关键字）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_incentive_policy")
public class FePartnerIncentivePolicyPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String type;
    private String name;
    private String partnerScope;
    private String baseType;
    private String calcType;
    private BigDecimal threshold;
    private BigDecimal rate;
    private BigDecimal tierBonusRate;
    private String bonusTierScope;
    private String period;
    private String status;
    private BigDecimal budget;
    private String policyDesc;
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
