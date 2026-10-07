package org.flowengine.reservation.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderTrace;
import org.flowengine.reservation.domain.enums.OperatorRoleEnum;
import org.flowengine.reservation.domain.enums.OrderActionEnum;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.exception.ReservationDomainException;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderTraceRepository;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.ServiceFlowConfig;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 状态流转执行器（应用层支撑组件）。
 * 20261007-chenweihua：所有状态变更都必须经过本类，这是「状态机是唯一判定入口」
 * 这条约定在代码上的落点。
 *
 * <p><b>本类解决的三件事</b>：
 * <ol>
 *   <li><b>判定收敛</b>：目标状态只问 {@link OrderStateMachine}，业务代码里不出现任何 if 判状态；</li>
 *   <li><b>并发安全</b>：更新走「status + version 双谓词」条件更新，影响行数 0 即抛并发异常，
 *       绝不静默覆盖——静默覆盖会让先操作的人以为成功了；</li>
 *   <li><b>审计完整</b>：每一次变更必然写一条轨迹，包括操作人与角色。
 *       轨迹漏写不会报错，只会让这单在事后无法解释，所以必须由框架统一写而不是各服务自觉写。</li>
 * </ol>
 *
 * <p><b>为什么落库成功后才改内存对象</b>：先改内存再落库，一旦落库失败（并发冲突）
 * 内存对象已经被改脏，后续的轨迹、通知都会按错误的状态计算。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTransitionSupport {

    private final OrderStateMachine stateMachine;
    private final FeRsvOrderRepository orderRepository;
    private final FeRsvOrderTraceRepository traceRepository;

    /**
     * 执行一次状态流转。
     *
     * @param order    订单（会被读，不会被改；新状态由本方法回写）
     * @param action   状态机动作
     * @param flow     服务环节开关
     * @param bizAction 业务动作（用于轨迹留痕与角色归口）
     * @param role     操作角色
     * @param reason   原因/备注
     * @return 流转后的状态
     */
    public OrderStatusEnum transit(FeRsvOrder order, OrderStateMachine.Action action,
                                   ServiceFlowConfig flow, OrderActionEnum bizAction,
                                   OperatorRoleEnum role, String reason) {
        OrderStatusEnum current = parseStatus(order.getStatus());
        OrderStatusEnum target = stateMachine.targetOf(current, action, flow);
        if (target == null) {
            throw ReservationDomainException.illegalTransition(current.getCode(), bizAction.getLabel());
        }
        int version = order.getVersion() == null ? 0 : order.getVersion();
        int rows = orderRepository.updateStatus(order.getId(), current.getCode(), version,
            target.getCode(), target.getStepNo());
        if (rows == 0) {
            // 状态或版本对不上：要么别人抢先改了，要么前端拿的是旧页面。
            // 两种情况对用户都是「刷新重试」，不必区分
            throw ReservationDomainException.concurrentModified();
        }
        writeTrace(order, bizAction, role, current, target, reason);
        order.setStatus(target.getCode()).setCurrentStep(target.getStepNo()).setVersion(version + 1);
        return target;
    }

    /**
     * 执行一次「落点已由调用方算好」的流转。
     * 20261007-chenweihua：只给下单这一个场景用——它的落点要同时看 need_pay 与 need_approval
     * 两个不属于状态机的事实（待支付态与审批闸口），没法表达成「当前态 + 动作」。
     *
     * <p><b>为什么仍然走本类而不是直接调仓储</b>：并发控制（status + version 双谓词）与
     * 轨迹留痕这两件事必须与 {@link #transit} 完全一致。若这里图省事直接 updateStatus，
     * 下单这条最关键的路径就会变成唯一「没有并发保护、没有轨迹」的流转。
     *
     * @param order  订单
     * @param target 目标状态，由调用方按业务规则算好
     * @param bizAction 业务动作
     * @param role   操作角色
     * @param reason 原因/备注
     * @return 流转后的状态
     */
    public OrderStatusEnum transitTo(FeRsvOrder order, OrderStatusEnum target,
                                     OrderActionEnum bizAction, OperatorRoleEnum role, String reason) {
        if (target == null) {
            throw new ServiceException("目标状态不能为空");
        }
        OrderStatusEnum current = parseStatus(order.getStatus());
        int version = order.getVersion() == null ? 0 : order.getVersion();
        int rows = orderRepository.updateStatus(order.getId(), current.getCode(), version,
            target.getCode(), target.getStepNo());
        if (rows == 0) {
            throw ReservationDomainException.concurrentModified();
        }
        writeTrace(order, bizAction, role, current, target, reason);
        order.setStatus(target.getCode()).setCurrentStep(target.getStepNo()).setVersion(version + 1);
        return target;
    }

    /**
     * 管理员重开（唯一的逆向流转）。
     * 20261007-chenweihua：重开强制要求原因，且轨迹里记录为 admin 角色——
     * 这是唯一能让已作废的单重新参与流程的通道，必须留下「谁救回来的、为什么」。
     *
     * @param order  订单
     * @param reason 重开原因，必填
     */
    public void reopen(FeRsvOrder order, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ServiceException("重开必须填写原因");
        }
        OrderStatusEnum current = parseStatus(order.getStatus());
        OrderStatusEnum target = stateMachine.reopenTarget(current);
        if (target == null) {
            throw new ServiceException("当前状态为「" + current.getCode() + "」，无需重开");
        }
        int version = order.getVersion() == null ? 0 : order.getVersion();
        int rows = orderRepository.updateStatus(order.getId(), current.getCode(), version,
            target.getCode(), target.getStepNo());
        if (rows == 0) {
            throw ReservationDomainException.concurrentModified();
        }
        writeTrace(order, OrderActionEnum.REOPEN, OperatorRoleEnum.ADMIN, current, target, reason);
        order.setStatus(target.getCode()).setCurrentStep(target.getStepNo()).setVersion(version + 1);
    }

    /**
     * 追加一条不改变状态的轨迹（如签到、催办、内容变更）。
     * 20261007-chenweihua：这类动作必须留痕但不能改状态——
     * 用 transit 会把它们推进到下一步，用「什么都不写」则会让「他到底签到没有」无从查证。
     *
     * @param order     订单
     * @param bizAction 业务动作
     * @param role      操作角色
     * @param reason    备注
     */
    public void trace(FeRsvOrder order, OrderActionEnum bizAction, OperatorRoleEnum role, String reason) {
        OrderStatusEnum current = parseStatus(order.getStatus());
        writeTrace(order, bizAction, role, current, current, reason);
    }

    /** 写轨迹。fromStatus 与 toStatus 相同时表示「状态未变的内容变更」 */
    private void writeTrace(FeRsvOrder order, OrderActionEnum bizAction, OperatorRoleEnum role,
                            OrderStatusEnum from, OrderStatusEnum to, String reason) {
        FeRsvOrderTrace trace = new FeRsvOrderTrace()
            .setOrderId(order.getId())
            .setStepNo(order.getCurrentStep())
            .setAction(bizAction.getCode())
            .setFromStatus(from.getCode())
            .setToStatus(to.getCode())
            .setOperatorId(currentUserId())
            .setOperatorName(currentUserName())
            .setOperatorRole(role == null ? bizAction.getRole().getCode() : role.getCode())
            .setReason(reason)
            .setCreateTime(LocalDateTime.now());
        traceRepository.insertTrace(trace);
    }

    /**
     * 解析状态码。
     * 20261007-chenweihua：脏状态码直接抛错而不是回落默认值——
     * 回落会让一张状态损坏的单被当成 draft 重新走一遍流程，重复占用库存。
     */
    public OrderStatusEnum parseStatus(String code) {
        return OrderStatusEnum.ofCode(code)
            .orElseThrow(() -> new ServiceException("订单状态异常（" + code + "），请联系管理员处理"));
    }

    /** 取当前登录用户；定时任务与免登链路没有登录态，返回 null 而不是抛错 */
    public Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 取当前登录用户名，用于轨迹展示。优先昵称，昵称为空回落登录名 */
    public String currentUserName() {
        try {
            String nickName = LoginHelper.getNickName();
            return nickName == null || nickName.isBlank() ? LoginHelper.getUsername() : nickName;
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前时间。集中一处便于将来统一换成可注入的时钟 */
    public LocalDateTime now() {
        return LocalDateTime.now();
    }
}
