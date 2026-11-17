package org.flowengine.partner.application.support;

import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.entity.FePartnerTerminalStore;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * 渠道门店/报单纯计算（契约 03 卷 §3.3，demo/channel.ts 单一口径逐字复刻）。
 * 20261116-chenweihua：不碰仓储、不碰登录态。
 *
 * <p>两块口径：
 * <ul>
 *   <li>{@link #checkSellout}：报单校验——仅「门店不存在」早退，其余逐条累积 issues；</li>
 *   <li>铺货率：coverageOf 比率 0–1；扩铺 coveredSkus=min(target, covered+4)，百分比 HALF_UP 取整。</li>
 * </ul>
 */
public final class ChannelCalc {

    private ChannelCalc() {
    }

    /**
     * 报单校验（demo checkSellout）。qty/amount 为 null 时跳过对应判定（demo 语义：undefined 不判）；
     * 服务层新建报单时把 null 归一为 0，从而命中「必须大于 0」。
     *
     * @param store         终端门店（null → 早退「门店不存在」）
     * @param storeLines    门店已铺产品线（JSON 解析在服务层）
     * @param skuInPricebook SKU 是否在价盘内（服务层跨域查价盘表后传入）
     */
    public static List<String> checkSellout(FePartnerTerminalStore store, List<String> storeLines,
                                            Long partnerId, String line, String sku, boolean skuInPricebook,
                                            BigDecimal qty, BigDecimal amount) {
        if (store == null) {
            return List.of("门店不存在");
        }
        List<String> issues = new ArrayList<>();
        if (!store.getPartnerId().equals(partnerId)) {
            issues.add("门店「" + store.getName() + "」不属于该伙伴");
        }
        if ("closed".equals(store.getStatus())) {
            issues.add("门店已闭店：" + (store.getCloseReason() == null ? "原因未记录" : store.getCloseReason()));
        }
        if ("renovating".equals(store.getStatus())) {
            issues.add("门店装修中，暂停下单");
        }
        List<String> lines = storeLines == null ? List.of() : storeLines;
        if (!lines.contains(line)) {
            issues.add("产品线「" + line + "」未在该门店铺货（已铺："
                    + (lines.isEmpty() ? "无" : String.join(" / ", lines)) + "）");
        }
        if (StringUtils.isBlank(sku)) {
            issues.add("未选择 SKU");
        } else if (!skuInPricebook) {
            issues.add("SKU「" + sku + "」不在价盘内");
        }
        if (qty != null && qty.compareTo(BigDecimal.ZERO) <= 0) {
            issues.add("数量必须大于 0");
        }
        if (amount != null && amount.compareTo(BigDecimal.ZERO) <= 0) {
            issues.add("金额必须大于 0");
        }
        return issues;
    }

    /** 铺货率（比率 0–1，scale 4 HALF_UP）；target<=0 返回 0 */
    public static BigDecimal coverageOf(int coveredSkus, int targetSkus) {
        if (targetSkus <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(coveredSkus)
                .divide(BigDecimal.valueOf(targetSkus), 4, RoundingMode.HALF_UP);
    }

    /** 扩铺后的覆盖 SKU 数：min(target, covered+4)（demo expand 口径） */
    public static int expandedCoveredSkus(int coveredSkus, int targetSkus) {
        return Math.min(targetSkus, coveredSkus + 4);
    }

    /** 铺货率百分比（HALF_UP 取整，demo 成功文案 (coverage*100).toFixed(0)）；target<=0 返回 0 */
    public static long coveragePercent(int coveredSkus, int targetSkus) {
        if (targetSkus <= 0) {
            return 0L;
        }
        return BigDecimal.valueOf(coveredSkus * 100L)
                .divide(BigDecimal.valueOf(targetSkus), 0, RoundingMode.HALF_UP)
                .longValue();
    }
}
