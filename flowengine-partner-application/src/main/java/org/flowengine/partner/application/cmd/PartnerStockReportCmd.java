package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 库存报表新增/修改入参（契约 03 卷通用资源 stockReport / 附录 A.40）。
 * 20261116-chenweihua：金额万元；health 为比率 0–1；缺省 0；归属缺省取当前登录人。
 */
@Data
public class PartnerStockReportCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 经销商名称（必填） */
    private String dealer;

    /** 期间（必填，如 2026-10） */
    private String period;

    /** 库存金额（万元，缺省 0） */
    private BigDecimal stock;

    /** 滞销金额（万元，缺省 0） */
    private BigDecimal slowMoving;

    /** 库存健康度（比率 0–1，缺省 0） */
    private BigDecimal health;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
