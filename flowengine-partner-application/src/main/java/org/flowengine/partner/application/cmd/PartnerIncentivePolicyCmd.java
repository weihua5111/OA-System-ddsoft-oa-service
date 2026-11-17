package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 统一激励政策新增/修改入参（契约 04 卷专项族 incentive / 附录 A.49，company 档）。
 * 20261116-chenweihua：type 五值枚举；calcType 四值 amount/qty/tier/achievement；
 * baseType 缺省 sell_out；partnerScope 缺省 all（分层码逗号分隔）；status 缺省 draft。
 * 字段以附录 A.49 为准（契约正文提到的 validFrom/validTo/tiers 不在附录形状内，不收）。
 */
@Data
public class PartnerIncentivePolicyCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 政策类型：rebate/mdf/spif/ship_debit/price_protection（必填） */
    private String type;

    /** 政策名称（必填） */
    private String name;

    /** 适用伙伴范围：all 或分层码逗号分隔（如 T1,T2），缺省 all */
    private String partnerScope;

    /** 计提基准：sell_in/sell_out，缺省 sell_out */
    private String baseType;

    /** 计算方式：amount/qty/tier/achievement（必填） */
    private String calcType;

    /** 门槛（万元或件，缺省 0） */
    private BigDecimal threshold;

    /** 计提比例 0–1 或单件计提额（万元/件，缺省 0） */
    private BigDecimal rate;

    /** 分层加成比例 0–1（缺省 0） */
    private BigDecimal tierBonusRate;

    /** 加成适用分层码逗号分隔（缺省空串） */
    private String bonusTierScope;

    /** 计提期间 yyyy-MM（必填） */
    private String period;

    /** 状态：draft/active/paused/expired，缺省 draft */
    private String status;

    /** 预算（万元，缺省 0） */
    private BigDecimal budget;

    /** 政策描述（缺省空串） */
    private String desc;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}