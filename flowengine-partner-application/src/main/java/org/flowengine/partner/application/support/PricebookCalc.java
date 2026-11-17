package org.flowengine.partner.application.support;

import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 价盘域纯计算（契约 03 卷 §3.4，demo/pricebook.ts 单一口径逐字复刻）。
 * 20261116-chenweihua：不碰仓储、不碰登录态，日期按 yyyy-MM-dd 字符串比较（与 demo 同序）。
 *
 * <p>三块口径：
 * <ul>
 *   <li>{@link #consistencyIssuesOf}：一致性 9 判定（促销价分支为 else-if 链 + 日期独立判定）；</li>
 *   <li>{@link #hierarchyError}：层级倒挂入口拦截（标准≥渠道≥授权）；</li>
 *   <li>{@link #hierarchyErrorAfterChange}：变更层级投影——把 newValue 代入对应档位后再判倒挂。
 *       demo 只投影 channelPrice/authPrice；standardPrice 为契约扩展（next.standard=newValue）。</li>
 * </ul>
 */
public final class PricebookCalc {

    private PricebookCalc() {
    }

    /** 一致性 9 判定（demo consistencyIssuesOf），返回该 SKU 的全部异常描述 */
    public static List<String> consistencyIssuesOf(FePartnerPriceItem p, String today) {
        List<String> issues = new ArrayList<>();
        if (p.getChannelPrice().compareTo(p.getStandardPrice()) > 0) {
            issues.add("渠道价高于标准价（层级倒挂）");
        }
        if (p.getAuthPrice().compareTo(p.getChannelPrice()) > 0) {
            issues.add("授权价高于渠道价（层级倒挂）");
        }
        if (p.getPromoPrice() != null) {
            if (p.getPromoPrice().compareTo(BigDecimal.ZERO) <= 0) {
                issues.add("促销价为零或负值");
            } else if (p.getPromoPrice().compareTo(p.getAuthPrice()) < 0) {
                issues.add("促销价低于授权价下限");
            } else if (p.getPromoPrice().compareTo(p.getChannelPrice()) >= 0) {
                issues.add("促销价不低于渠道价（无折扣）");
            }
            if (StringUtils.isBlank(p.getPromoStart()) || StringUtils.isBlank(p.getPromoEnd())) {
                issues.add("促销价缺少起止日期");
            } else if (p.getPromoStart().compareTo(p.getEffectiveFrom()) < 0
                    || p.getPromoEnd().compareTo(p.getEffectiveTo()) > 0) {
                issues.add("促销期超出价盘有效期");
            }
        }
        if ("active".equals(p.getStatus()) && p.getEffectiveTo().compareTo(today) < 0) {
            issues.add("已过有效期仍标「生效中」");
        }
        if ("active".equals(p.getStatus()) && p.getPolicyId() == null) {
            issues.add("授权价未绑定返利政策");
        }
        return issues;
    }

    /** 层级倒挂判定：返回首条错误文案，无倒挂返回 null */
    public static String hierarchyError(BigDecimal standardPrice, BigDecimal channelPrice, BigDecimal authPrice) {
        if (channelPrice.compareTo(standardPrice) > 0) {
            return "渠道价不能高于标准价";
        }
        if (authPrice.compareTo(channelPrice) > 0) {
            return "授权价不能高于渠道价";
        }
        return null;
    }

    /**
     * 变更层级投影：把 newValue 代入 field 对应档位后判倒挂。
     * promoPrice 变更不影响三档层级，返回 null（促销守卫在服务层另行判定）。
     */
    public static String hierarchyErrorAfterChange(FePartnerPriceItem p, String field, BigDecimal newValue) {
        BigDecimal standard = p.getStandardPrice();
        BigDecimal channel = p.getChannelPrice();
        BigDecimal auth = p.getAuthPrice();
        if ("standardPrice".equals(field)) {
            standard = newValue;
        } else if ("channelPrice".equals(field)) {
            channel = newValue;
        } else if ("authPrice".equals(field)) {
            auth = newValue;
        }
        return hierarchyError(standard, channel, auth);
    }
}
