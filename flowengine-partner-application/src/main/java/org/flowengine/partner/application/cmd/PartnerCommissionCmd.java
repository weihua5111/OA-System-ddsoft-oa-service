package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 佣金快照新增/修改入参（契约 05 卷 §5.1 桥接 commission / 附录 A.45，owner 档）。
 * 20261116-chenweihua：deal 是关联商机名称文本（非 id 引用）；amount/rate 缺省 0；
 * rate 存 0–1（契约比率铁律）；status 仅 calc/approved/paid，缺省 calc。
 */
@Data
public class PartnerCommissionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴名称（必填） */
    private String partner;

    /** 关联商机名称（必填） */
    private String deal;

    /** 佣金金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 佣金比率 0–1（缺省 0） */
    private BigDecimal rate;

    /** 状态：calc/approved/paid，缺省 calc */
    private String status;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}