package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴采购贡献持久化对象（fe_partner_contribution，迁移 55）。
 * partner_id 即主键（自然键，IdType.INPUT，非雪花）；附录 A.100.24 未列 version ⇒ 无 @Version。
 * 只存原始贡献字段；RFM/强度/风险等派生由服务层跨域合成不落库。零 XML、零裸 SQL。
 * amount/gross_profit numeric(18,2) → BigDecimal（gross_profit 可负）；last_order_days/orders integer。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_contribution")
public class FePartnerContributionPO {

    @TableId(value = "partner_id", type = IdType.INPUT)
    private Long partnerId;

    private BigDecimal amount;

    private BigDecimal grossProfit;

    private Integer lastOrderDays;

    private Integer orders;

    private String remark;

    private String delFlag;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}