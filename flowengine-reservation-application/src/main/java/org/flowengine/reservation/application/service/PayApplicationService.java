package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.OrderPayVO;
import org.flowengine.reservation.application.cmd.OrderCancelCmd;
import org.flowengine.reservation.application.cmd.PayConfirmCmd;
import org.flowengine.reservation.application.cmd.PayRefundCmd;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderPay;
import org.flowengine.reservation.domain.enums.OperatorRoleEnum;
import org.flowengine.reservation.domain.enums.OrderActionEnum;
import org.flowengine.reservation.domain.gateway.CredentialGateway;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.repository.FeRsvOrderPayRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 支付与退费应用服务（P3-8）。
 * 20261007-chenweihua：运行域只做两件事——线下收款确认把单从待支付推进下去，
 * 以及取消时触发退费。金额计算、渠道能力、原路退回全部归支付子域（P5 的
 * {@link OrderPayApplicationService}），运行域只传「收了多少」「为什么要退」。
 *
 * <p><b>为什么不在运行域算退费金额</b>：退费规则（全额退 / 扣手续费 / 不退）与渠道能力
 * 由支付子域掌握。若运行域自己算，规则改了之后历史单会按旧规则退，
 * 账目上出现无法解释的差额，而这类差额在财务对账时才会暴露。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PayApplicationService {

    /** 线下收款默认渠道：窗口缴费、对公转账都属于这一类 */
    private static final String DEFAULT_OFFLINE_CHANNEL = "offline";

    private final FeRsvOrderRepository orderRepository;
    private final FeRsvOrderPayRepository payRepository;
    private final OrderPayApplicationService payService;
    private final OrderApplicationService orderApplicationService;
    private final ServiceConfigGateway serviceConfigGateway;
    private final OrderNotifySupport notifySupport;
    private final OrderTransitionSupport transitionSupport;
    private final CredentialGateway credentialGateway;

    /**
     * 线下收款确认。
     *
     * @param cmd 收款入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(PayConfirmCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        if (!OrderStatusEnum.PENDING_PAYMENT.equals(status)) {
            throw new ServiceException("该预约当前不是待支付状态，无法确认收款");
        }
        BigDecimal amount = cmd.amount() == null ? order.getPayAmount() : cmd.amount();
        if (amount == null || amount.signum() <= 0) {
            throw new ServiceException("收款金额必须大于 0");
        }
        String channel = StringUtils.isBlank(cmd.channel()) ? DEFAULT_OFFLINE_CHANNEL : cmd.channel();
        Long userId = currentUserId();

        Long payId = payService.recordPay(order.getId(), order.getOrderNo(), "pay", amount, channel,
            cmd.tradeNo(), null, userId);
        payService.confirmPay(payId, userId);

        order.setPayStatus("paid");
        orderRepository.update(order);
        // 缴费完成后回到主链：状态机从 pending_payment 走 PAY 落到 submitted，
        // 再按九项开关短路推进到第一个需要停下等人的状态
        OrderStatusEnum landed = transitionSupport.transit(order, OrderStateMachine.Action.PAY, profile.getFlowConfig(),
            OrderActionEnum.PAY, OperatorRoleEnum.APPLICANT, "线下收款确认");
        // 20261007-联调修复：与提交/确认链一致，支付后若直接落到 confirmed 及之后，
        // 也必须按 autoIssueCredential 签发凭证，否则付了钱拿不到凭证
        if (landed.getStepNo() >= OrderStatusEnum.CONFIRMED.getStepNo()
            && profile.isAutoIssueCredential()) {
            credentialGateway.issue(order.getId(), profile.getCredentialType());
        }
        notifySupport.toApplicant(order, "paid", "您的预约已确认收款：" + order.getOrderNo());
        log.info("线下收款确认 orderId={} amount={} channel={}", order.getId(), amount, channel);
    }

    /**
     * 退费。
     * 20261007-chenweihua：退费必然伴随取消——只退钱不取消，名额还占着，
     * 而用户以为已经处理完了。因此本方法在订单尚未取消时先取消，再退费。
     *
     * @param cmd 退费入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void refund(PayRefundCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        if (StringUtils.isBlank(cmd.reason())) {
            throw new ServiceException("请填写退费原因");
        }
        Long userId = currentUserId();
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        if (!status.isTerminal()) {
            // 未作废就先作废：取消会顺带释放库存、撤销凭证、递补候补
            orderApplicationService.cancel(new OrderCancelCmd(order.getId(), "refund", cmd.reason()));
            order = requireOrder(cmd.orderId());
        }
        BigDecimal amount = cmd.refundFee() == null ? order.getPayAmount() : cmd.refundFee();
        if (amount == null || amount.signum() <= 0) {
            throw new ServiceException("退费金额必须大于 0");
        }
        // 原支付流水置为已退（支付子域的模型：退款是对原流水的状态推进）
        FeRsvOrderPay original = findSuccessfulPay(order.getId());
        if (original != null) {
            payService.refund(original.getId(), userId);
        }
        // 另记一条退费流水供财务对账：只改原流水状态的话，
        // 「这个月退了多少」需要按状态变更时间反推，对账成本很高
        payService.recordPay(order.getId(), order.getOrderNo(), "refund", amount,
            DEFAULT_OFFLINE_CHANNEL, null, "full", userId);
        order.setPayStatus("refunded");
        orderRepository.update(order);
        notifySupport.toApplicant(order, "refunded", "您的预约已取消并办理退费：" + order.getOrderNo());
        log.info("退费完成 orderId={} amount={} reason={}", order.getId(), amount, cmd.reason());
    }

    /**
     * 订单支付流水（详情页支付区块）。
     * 20261007-chenweihua：出参改为 {@link OrderPayVO} 而不是领域实体——
     * 实体映射的是表结构，出参承诺的是对外字段，两者混用会让「加一个实体字段」
     * 变成一次静默的契约变更。
     *
     * @param orderId 订单主键
     * @return 流水列表
     */
    public List<OrderPayVO> listPay(Long orderId) {
        List<FeRsvOrderPay> rows = payRepository.listByOrder(orderId);
        List<OrderPayVO> result = new ArrayList<>(rows.size());
        for (FeRsvOrderPay pay : rows) {
            result.add(toPayVO(pay));
        }
        return result;
    }

    /** 实体 → 出参：显式逐字段赋值，不引 BeanUtils。用反射做「同名同类型就拷」会在实体改字段时静默丢字段 */
    private OrderPayVO toPayVO(FeRsvOrderPay pay) {
        OrderPayVO vo = new OrderPayVO();
        vo.setId(str(pay.getId()));
        vo.setOrderId(str(pay.getOrderId()));
        vo.setOrderNo(pay.getOrderNo());
        vo.setAmount(pay.getAmount());
        vo.setDirection(pay.getDirection());
        vo.setPayChannel(pay.getPayChannel());
        vo.setTradeNo(pay.getTradeNo());
        vo.setRefundRule(pay.getRefundRule());
        vo.setRefundFee(pay.getRefundFee());
        vo.setStatus(pay.getStatus());
        vo.setOperatorUserId(str(pay.getOperatorUserId()));
        vo.setPaidTime(pay.getPaidTime());
        vo.setRefundTime(pay.getRefundTime());
        vo.setRemark(pay.getRemark());
        vo.setCreateTime(pay.getCreateTime());
        return vo;
    }

    private String str(Long id) {
        return id == null ? null : String.valueOf(id);
    }

    // ================================================================== 内部

    private FeRsvOrderPay findSuccessfulPay(Long orderId) {
        for (FeRsvOrderPay pay : payRepository.listByOrder(orderId)) {
            if ("pay".equals(pay.getDirection()) && "success".equals(pay.getStatus())) {
                return pay;
            }
        }
        return null;
    }

    private FeRsvOrder requireOrder(Long id) {
        if (id == null) {
            throw new ServiceException("订单ID不能为空");
        }
        FeRsvOrder order = orderRepository.selectById(id);
        if (order == null) {
            throw new ServiceException("预约单不存在或已被删除");
        }
        return order;
    }

    private ServiceBookingProfile requireProfile(Long serviceId) {
        ServiceBookingProfile profile = serviceConfigGateway.load(serviceId);
        if (profile == null) {
            throw new ServiceException("服务不存在或已下线，无法继续操作");
        }
        return profile;
    }

    private Long currentUserId() {
        try {
            return org.flowengine.common.satoken.utils.LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
