package org.flowengine.partner.application.support;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.entity.FePartnerAuthorization;
import org.flowengine.partner.domain.entity.FePartnerChannelOrder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 授权域纯计算（契约 03 卷 §3.2，demo/authorization.ts 单一口径逐字复刻）。
 * 20261116-chenweihua：不碰仓储、不碰登录态，日期按 yyyy-MM-dd 字符串比较（与 demo 同序）。
 *
 * <p>三块口径：
 * <ul>
 *   <li>{@link #authIssuesOf}：健康结论 5 判定（独立 if，按 demo 顺序累积）；</li>
 *   <li>{@link #checkOrder}：越权下单校验（越区/越线/暂停/终止/过期/未生效/额度，顺序与文案同 demo）；</li>
 *   <li>{@link #sumOpenAmount}：额度占用只认未结清订单，结清即释放。</li>
 * </ul>
 */
public final class AuthorizationCalc {

    private AuthorizationCalc() {
    }

    /** 授权 + 解析后的区域/产品线（JSON 解析在应用服务，Calc 保持纯净） */
    @Getter
    @RequiredArgsConstructor
    public static class AuthView {
        private final FePartnerAuthorization auth;
        private final List<String> regions;
        private final List<String> lines;
    }

    /** 下单校验结果：匹配到的授权 id（无授权时 null）+ 结论列表 */
    @Getter
    @RequiredArgsConstructor
    public static class OrderCheckResult {
        private final Long authId;
        private final List<String> issues;
    }

    /**
     * 结构性异常 5 判定（demo authIssuesOf）：
     * 过期仍生效 / 零额度 / 缺区域 / 缺产品线 / 暂停缺原因。
     */
    public static List<String> authIssuesOf(FePartnerAuthorization a, List<String> regions,
                                            List<String> lines, String today) {
        List<String> issues = new ArrayList<>();
        if ("active".equals(a.getStatus()) && a.getValidTo().compareTo(today) < 0) {
            issues.add("已过有效期仍标「生效中」");
        }
        if (a.getCreditLimit() == null || a.getCreditLimit().compareTo(BigDecimal.ZERO) <= 0) {
            issues.add("授信额度为零或负值");
        }
        if (regions == null || regions.isEmpty()) {
            issues.add("授权区域缺失");
        }
        if (lines == null || lines.isEmpty()) {
            issues.add("授权产品线缺失");
        }
        if ("suspended".equals(a.getStatus()) && StringUtils.isBlank(a.getSuspendReason())) {
            issues.add("暂停缺少原因");
        }
        return issues;
    }

    /**
     * 越权下单校验（demo checkOrder，单一口径）。
     *
     * @param auths       该伙伴全部授权（create_time DESC，服务层保证顺序）
     * @param mode        new＝新单（占用+本单）/ open＝存量未结清（占用已含本单）/ settled＝不查额度
     * @param orderDate   订单日期，null 按 today
     * @param occupancyOf 按授权取未结清占用（服务层注入仓储查询，Calc 不碰仓储）
     */
    public static OrderCheckResult checkOrder(List<AuthView> auths, String region, String line,
                                              BigDecimal amount, String mode, String orderDate, String today,
                                              Function<AuthView, BigDecimal> occupancyOf) {
        if (auths == null || auths.isEmpty()) {
            return new OrderCheckResult(null, List.of("无授权：该伙伴未取得任何经销授权"));
        }
        AuthView matched = auths.stream()
                .filter(v -> v.getRegions().contains(region) && v.getLines().contains(line))
                .findFirst()
                .orElse(auths.get(0));
        FePartnerAuthorization a = matched.getAuth();
        List<String> issues = new ArrayList<>();
        if (!matched.getRegions().contains(region)) {
            issues.add("越区：「" + region + "」不在授权区域（" + String.join(" / ", matched.getRegions()) + "）");
        }
        if (!matched.getLines().contains(line)) {
            issues.add("越产品线：「" + line + "」不在授权产品线（" + String.join(" / ", matched.getLines()) + "）");
        }
        if ("suspended".equals(a.getStatus())) {
            issues.add("授权已暂停：暂停期间禁止下单");
        }
        if ("terminated".equals(a.getStatus())) {
            issues.add("授权已终止：合作已结束");
        }
        String date = orderDate == null ? today : orderDate;
        boolean inPeriod = a.getValidFrom().compareTo(date) <= 0 && a.getValidTo().compareTo(date) >= 0;
        if ("expired".equals(a.getStatus()) || a.getValidTo().compareTo(date) < 0) {
            issues.add("授权已过期：有效期至 " + a.getValidTo());
        } else if (a.getValidFrom().compareTo(date) > 0) {
            issues.add("授权未生效：" + a.getValidFrom() + " 起生效");
        }
        // 额度只在授权有效时校验——已过期/暂停的单已被状态拦截，再报超额是噪音（demo 20261114 注释）
        if ("active".equals(a.getStatus()) && inPeriod && !"settled".equals(mode)) {
            BigDecimal occ = occupancyOf.apply(matched);
            BigDecimal projected = "new".equals(mode) ? occ.add(amount) : occ;
            if (projected.compareTo(a.getCreditLimit()) > 0) {
                issues.add("new".equals(mode)
                        ? "超出授信额度：占用 " + num(occ) + " + 本单 " + num(amount)
                                + " > 额度 " + num(a.getCreditLimit()) + "（万元）"
                        : "超出授信额度：占用 " + num(occ) + " > 额度 " + num(a.getCreditLimit()) + "（万元）");
            }
        }
        return new OrderCheckResult(a.getId(), issues);
    }

    /** 未结清订单金额合计（null 金额按 0） */
    public static BigDecimal sumOpenAmount(List<FePartnerChannelOrder> orders) {
        BigDecimal sum = BigDecimal.ZERO;
        if (orders != null) {
            for (FePartnerChannelOrder order : orders) {
                if (order.getAmount() != null) {
                    sum = sum.add(order.getAmount());
                }
            }
        }
        return sum;
    }

    /** 金额文案渲染：去尾零（与 demo JS number 渲染一致，120.00 → 120） */
    public static String num(BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }
}
