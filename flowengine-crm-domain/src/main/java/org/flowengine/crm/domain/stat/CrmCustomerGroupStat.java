package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 客户分组聚合结果。
 * 20261026-chenweihua：分组值保持原样（枚举 code 或文本列原值），
 * 翻译成展示文案是应用层的事 ——
 * 取数层一旦开始翻译，就得为每个维度各写一份翻译表，维度一多必然漏。
 */
@Data
public class CrmCustomerGroupStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分组值（原始值） */
    private String groupValue;

    /** 该分组客户数 */
    private Long newCount;

    /** 该分组客户的跟进次数合计 */
    private Long followupCount;

    /** 该分组客户的成交金额合计 */
    private BigDecimal dealAmount;
}
