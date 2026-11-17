package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 销售目标新增/修改入参（契约 03 卷通用资源 target / 附录 A.34）。
 * 20261116-chenweihua：金额万元；target / achieved 缺省 0；归属缺省取当前登录人。
 */
@Data
public class PartnerSalesTargetCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 关联伙伴 id（可空；achievement 按 partnerId+period 统计） */
    private Long partnerId;

    /** 经销商名称（必填） */
    private String dealer;

    /** 期间（必填，如 2026 / 2026Q4） */
    private String period;

    /** 目标金额（万元，缺省 0） */
    private BigDecimal target;

    /** 已完成金额（万元，缺省 0） */
    private BigDecimal achieved;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
