package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.entity.FeRsvOrderPay;
import org.flowengine.reservation.domain.repository.FeRsvOrderPayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * 支付 / 退费应用服务。
 * 20261007-chenweihua：P5。本期不做三方网关直连，只做「状态机 + 渠道占位 +
 * 线下收款确认 + 退费规则」：
 * <pre>
 *   支付方向 pay：     pending → success（失败终态 failed）
 *   退费方向 refund：  pending → refunded
 * </pre>
 * 防重复回调双保险：插入前按 uk(orderId+direction+tradeNo) 查重 + 唯一键兜底；
 * 状态推进带「当前状态谓词」，并发回调只会成功一次。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderPayApplicationService {

    private static final Set<String> PAY_CHANNELS = Set.of("wechat", "alipay", "union", "offline", "transfer");

    private final FeRsvOrderPayRepository payRepository;

    /**
     * 记一笔支付/退费流水（pending 起）。重复回调按 uk 幂等：已存在直接返回既有流水。
     *
     * @param orderId    订单
     * @param orderNo    单号快照
     * @param direction  pay / refund
     * @param amount     金额，恒为正数（方向由 direction 表达）
     * @param payChannel wechat/alipay/union/offline/transfer
     * @param tradeNo    外部交易号（线下单可由后端生成）
     * @param refundRule 退费规则 full/ratio/none，退费流水必填
     * @param operatorUserId 线下确认操作人
     * @return 流水 ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long recordPay(Long orderId, String orderNo, String direction, BigDecimal amount,
                          String payChannel, String tradeNo, String refundRule, Long operatorUserId) {
        if (orderId == null) {
            throw new ServiceException("支付流水必须关联订单");
        }
        if (!"pay".equals(direction) && !"refund".equals(direction)) {
            throw new ServiceException("流水方向必须是 pay 或 refund");
        }
        if (amount == null || amount.signum() <= 0) {
            // 金额恒为正：带符号金额会让退款总额对账 SQL 变成负数求和
            throw new ServiceException("金额必须为正数");
        }
        if (payChannel == null || !PAY_CHANNELS.contains(payChannel)) {
            throw new ServiceException("不支持的支付渠道：" + payChannel);
        }
        if ("refund".equals(direction) && ("none".equals(refundRule) || refundRule == null)) {
            throw new ServiceException("退费流水必须指定退费规则（full/ratio）");
        }
        String trade = tradeNo == null || tradeNo.isBlank()
                ? "OFFLINE-" + orderId + "-" + System.currentTimeMillis()
                : tradeNo.trim();

        FeRsvOrderPay exists = payRepository.selectByTrade(orderId, direction, trade);
        if (exists != null) {
            // 幂等：同一交易号重复回调直接返回既有流水，不再插第二笔
            log.info("支付流水重复回调，返回既有流水 id={} tradeNo={}", exists.getId(), trade);
            return exists.getId();
        }

        FeRsvOrderPay pay = new FeRsvOrderPay()
                .setOrderId(orderId)
                .setOrderNo(orderNo)
                .setAmount(amount)
                .setDirection(direction)
                .setPayChannel(payChannel)
                .setTradeNo(trade)
                .setRefundRule(refundRule)
                .setStatus("pending")
                .setOperatorUserId(operatorUserId);
        payRepository.insert(pay);
        return pay.getId();
    }

    /** 确认收款：pending → success（线下确认 / 网关成功回调） */
    @Transactional(rollbackFor = Exception.class)
    public void confirmPay(Long payId, Long operatorUserId) {
        FeRsvOrderPay pay = require(payId);
        transition(pay, "pending", "success", null, operatorUserId, "收款确认");
    }

    /** 标记支付失败：pending → failed（终态，重试需新流水） */
    @Transactional(rollbackFor = Exception.class)
    public void failPay(Long payId, Long operatorUserId) {
        FeRsvOrderPay pay = require(payId);
        transition(pay, "pending", "failed", null, operatorUserId, "支付失败");
    }

    /**
     * 退费：success → refunded。
     * 手续费本期不单独落库（transitionStatus 只推状态），
     * 扣费金额记录在退费流水 remark 中，避免二次 UPDATE 引入新竞态。
     */
    @Transactional(rollbackFor = Exception.class)
    public void refund(Long payId, Long operatorUserId) {
        FeRsvOrderPay pay = require(payId);
        if (!"pay".equals(pay.getDirection())) {
            throw new ServiceException("只有支付流水可以退费");
        }
        transition(pay, "success", "refunded", LocalDateTime.now(), operatorUserId, "退费");
    }

    /** 订单支付流水（订单详情支付区块） */
    public List<FeRsvOrderPay> listByOrder(Long orderId) {
        return payRepository.listByOrder(orderId);
    }

    // ------------------------------------------------------------------ 内部

    private FeRsvOrderPay require(Long payId) {
        FeRsvOrderPay pay = payId == null ? null : payRepository.selectById(payId);
        if (pay == null) {
            throw new ServiceException("支付流水不存在：" + payId);
        }
        return pay;
    }

    /** 带当前状态谓词推进；影响行数 0 即并发下状态已变，重读校验，不盲目报错 */
    private void transition(FeRsvOrderPay pay, String expect, String next,
                            LocalDateTime timePoint, Long operatorUserId, String action) {
        int rows = payRepository.transitionStatus(pay.getId(), expect, next, timePoint, operatorUserId);
        if (rows == 0) {
            FeRsvOrderPay latest = payRepository.selectById(pay.getId());
            if (latest != null && next.equals(latest.getStatus())) {
                // 幂等：重复回调但目标状态已达成，视为成功
                log.info("支付流水重复{}，目标状态已达成 payId={}", action, pay.getId());
                return;
            }
            throw new ServiceException("流水状态为 " + (latest == null ? "未知" : latest.getStatus())
                    + "，无法执行「" + action + "」（期望 " + expect + "）");
        }
        log.info("支付流水{}成功 payId={} {}→{}", action, pay.getId(), expect, next);
    }
}
