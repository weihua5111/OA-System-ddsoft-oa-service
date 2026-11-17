package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 动销汇总新增/修改入参（契约 03 卷通用资源 sellOut / 附录 A.46）。
 * 20261116-chenweihua：桥接简化形状，与专项终端动销订单（channel/sellout）是两个资源；
 * 金额万元，缺省 0；归属缺省取当前登录人。
 *
 * <p>命名说明：终端报单入参为 {@link PartnerSelloutCmd}——两者仅大小写差异（Sellout / SellOut），
 * Windows 大小写不敏感文件系统会同名覆盖，故本桥接侧加 Summary 后缀。
 */
@Data
public class PartnerSellOutSummaryCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 经销商名称（必填） */
    private String dealer;

    /** 期间（必填，如 2026-10） */
    private String period;

    /** SKU（必填） */
    private String sku;

    /** 动销数量（缺省 0） */
    private BigDecimal sold;

    /** 动销金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
