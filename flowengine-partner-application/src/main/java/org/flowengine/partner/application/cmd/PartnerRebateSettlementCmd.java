package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 返利结算新增/修改入参（契约 04 卷通用资源 rebateSettlement / 附录 A.38，owner 档）。
 * 20261116-chenweihua：policy 是政策名称文本（非 id 引用）；base 为结算基数（万元）；
 * status 仅 calc/confirmed/paid，缺省 calc。
 */
@Data
public class PartnerRebateSettlementCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 经销商名称（必填） */
    private String dealer;

    /** 政策名称文本（必填） */
    private String policy;

    /** 结算期间（必填） */
    private String period;

    /** 结算基数（万元，缺省 0） */
    private BigDecimal base;

    /** 返利比率 0–1（缺省 0） */
    private BigDecimal rate;

    /** 结算金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 状态：calc/confirmed/paid，缺省 calc */
    private String status;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}