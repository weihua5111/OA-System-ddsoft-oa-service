package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 终端报单入参（契约 03 卷 §3.3 POST /partner/channel/sellout）。
 * 20261116-chenweihua：orderNo / orderDate / status 服务端维护；
 * 门店归属/状态/铺货/SKU/数量/金额校验走 ChannelCalc.checkSellout（累积 issues）。
 *
 * <p>命名说明：桥接动销汇总（/partner/sellOut）入参为 {@link PartnerSellOutSummaryCmd}——
 * 两者仅大小写差异（Sellout / SellOut），Windows 大小写不敏感文件系统会同名覆盖，故桥接侧加 Summary 后缀。
 */
@Data
public class PartnerSelloutCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 伙伴 id（必带） */
    private Long partnerId;

    /** 终端门店 id（必带，须属于该伙伴） */
    private Long storeId;

    /** SKU（必带，须在价盘内） */
    private String sku;

    /** 产品线（必带，须在该门店铺货范围内） */
    private String line;

    /** 数量（必须大于 0） */
    private BigDecimal qty;

    /** 金额（万元，必须大于 0） */
    private BigDecimal amount;
}
