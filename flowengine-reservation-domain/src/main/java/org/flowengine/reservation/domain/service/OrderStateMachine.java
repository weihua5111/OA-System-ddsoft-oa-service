package org.flowengine.reservation.domain.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.valueobject.ServiceFlowConfig;

import java.util.EnumSet;
import java.util.Set;

/**
 * 订单状态机（领域服务）
 * 20261007-chenweihua：依据功能方案 §5.2 主链路流转图实现，是本系统<b>唯一的流转判定入口</b>。
 *
 * <p><b>为什么必须收敛到一处</b>：若各应用服务自己写 if 判状态，十几处判定迟早会漂移，
 * 表现为「该跳受理却卡在待派单」这类难查问题。所以约定：状态变更只能问本类要目标状态，
 * 拿到 null 就说明动作非法、必须抛业务异常（见应用层 OrderTransitionService）。
 *
 * <p><b>不可逆跳</b>：本类不提供 {@code setStatus(target)} 这类任意改态的口子，
 * 只能「当前态 + 动作」求目标态。终态一律拒绝业务流转，管理员重开走独立通道并强制留轨迹。
 *
 * <p><b>短路推进</b>：九项 need_* 开关关闭时，对应环节在流转中自动跳过。
 * 实现为一个从起点出发的推进循环，一次调用就把所有关闭的环节跨过去，
 * 返回第一个<b>需要停下来等人操作</b>的状态——调用方不必关心本服务跳过了几环。
 */
@Slf4j
public class OrderStateMachine {

    /**
     * 短路推进的最大轮数。
     * 20261007-chenweihua：正常配置下最多跨 9 环，留 12 轮余量；设上限而不是靠条件判断退出，
     * 是为了万一后续加开关时写出环，也不会把请求线程挂死。
     */
    private static final int MAX_ADVANCE_ROUNDS = 12;

    /**
     * 不触发短路推进的动作。
     * 20261007-chenweihua（P3 补充）：改约、转派、签到只是「改内容不改进度」，
     * 取消/驳回/爽约/过号/过期则直接落到终态。这两类动作若也走 {@link #autoAdvance}，
     * 会出现「签到一下订单就从待服务跳到待填表单」这种跳步，
     * 以及「取消了又被推进到后续环节」这种终态被复活的事故。
     */
    private static final Set<Action> NON_ADVANCING = EnumSet.of(Action.CANCEL, Action.REJECT,
        Action.PROVIDER_REJECT, Action.NOSHOW, Action.PASSED, Action.EXPIRE, Action.RESCHEDULE,
        Action.TRANSFER, Action.CHECKIN);

    /**
     * 执行一个动作后的落点。
     *
     * @param current 当前状态
     * @param action  动作
     * @param flow   服务环节开关
     * @return 目标状态；当前态不接受该动作时返回 null，由调用方抛业务异常
     */
    public OrderStatusEnum targetOf(OrderStatusEnum current, Action action, ServiceFlowConfig flow) {
        OrderStatusEnum landed = landOn(current, action);
        if (landed == null) {
            return null;
        }
        return NON_ADVANCING.contains(action) ? landed : autoAdvance(landed, flow);
    }

    /**
     * 动作落点表：只管「做完这个动作停在哪个状态」，开关短路交给 {@link #autoAdvance}。
     * 这样两张关注点分离：加新动作只改本方法，调开关只改推进链。
     */
    private OrderStatusEnum landOn(OrderStatusEnum current, Action action) {
        // 终态与过号态不接受业务流转。过号不是终态（可重排/改约救回），
        // 但也不能直接往下走，必须先由应用层处理过号事件，故一律拒绝。
        if (current.isTerminal() || current == OrderStatusEnum.PASSED) {
            log.debug("状态 {} 不接受动作 {}", current.getCode(), action);
            return null;
        }
        return switch (action) {
            case SUBMIT -> current == OrderStatusEnum.DRAFT ? OrderStatusEnum.SUBMITTED : null;
            // 待支付的单缴费后回到 submitted 起点，再由推进链决定要不要跳过受理
            case PAY -> current == OrderStatusEnum.PENDING_PAYMENT ? OrderStatusEnum.SUBMITTED : null;
            // 审批通过与缴费同落点：审批是 submitted 之前的闸口，通过后仍从 submitted 起步。
            // 落在 submitted 而不是 accepted，是为了让 need_accept 开关继续生效——
            // 否则开了审批的服务会强制跳过受理环节。
            case APPROVE -> current == OrderStatusEnum.SUBMITTED
                || current == OrderStatusEnum.PENDING_PAYMENT ? OrderStatusEnum.SUBMITTED : null;
            case ACCEPT -> current == OrderStatusEnum.SUBMITTED ? OrderStatusEnum.ACCEPTED : null;
            case DISPATCH -> current == OrderStatusEnum.ACCEPTED ? OrderStatusEnum.ASSIGNED : null;
            case PROVIDER_CONFIRM -> current == OrderStatusEnum.ASSIGNED
                ? OrderStatusEnum.PROVIDER_CONFIRMED : null;
            case APPLICANT_CONFIRM -> current == OrderStatusEnum.PROVIDER_CONFIRMED
                ? OrderStatusEnum.CONFIRMED : null;
            // 服务表单既可从 CONFIRMED 进入（预约成立即要填），也可在 PENDING_SERVICE_FORM 上暂存后再提交
            case SUBMIT_SERVICE_FORM -> current == OrderStatusEnum.CONFIRMED
                || current == OrderStatusEnum.PENDING_SERVICE_FORM ? OrderStatusEnum.READY : null;
            case START -> current == OrderStatusEnum.READY ? OrderStatusEnum.SERVICING : null;
            case FINISH -> current == OrderStatusEnum.SERVICING ? OrderStatusEnum.FINISHED : null;
            case CONFIRM_RESULT -> current == OrderStatusEnum.FINISHED
                ? OrderStatusEnum.RESULT_CONFIRMED : null;
            case REVIEW -> current == OrderStatusEnum.RESULT_CONFIRMED
                ? OrderStatusEnum.COMPLETED : null;
            case CHECKIN -> checkinableStatuses().contains(current) ? current : null;
            // ---- 以下为 P3 运行域补充的异常流转与「只改内容不改进度」的动作 ----
            // 改约与转派不改变进度：改完仍停在原状态等人处理，推进链不参与
            case RESCHEDULE -> reschedulableStatuses().contains(current) ? current : null;
            case TRANSFER -> current == OrderStatusEnum.ASSIGNED ? OrderStatusEnum.ASSIGNED : null;
            case CANCEL -> cancellableStatuses().contains(current) ? OrderStatusEnum.CANCELLED : null;
            case REJECT -> rejectableStatuses().contains(current) ? OrderStatusEnum.REJECTED : null;
            // 受约人拒单不判死：退回待派单由派单员重派，重派次数由应用层按 defer_times 控制
            case PROVIDER_REJECT -> current == OrderStatusEnum.ASSIGNED
                ? OrderStatusEnum.ACCEPTED : null;
            case NOSHOW -> noshowableStatuses().contains(current) ? OrderStatusEnum.NOSHOW : null;
            case PASSED -> passableStatuses().contains(current) ? OrderStatusEnum.PASSED : null;
            case EXPIRE -> current == OrderStatusEnum.PASSED ? null : OrderStatusEnum.EXPIRED;
        };
    }

    /**
     * 可驳回的状态集合。
     * 20261007-chenweihua：受理驳回在 submitted，受约人驳回走 {@link Action#PROVIDER_REJECT} 单独退回，
     * 二者语义不同——前者是「申请不合格」，后者是「排不了这单」。
     */
    public Set<OrderStatusEnum> rejectableStatuses() {
        return EnumSet.of(OrderStatusEnum.SUBMITTED, OrderStatusEnum.ASSIGNED);
    }

    /**
     * 可被标定爽约的状态集合：预约成立后到服务开始前未签到。
     * ASSIGNED/PROVIDER_CONFIRMED 不在其中——那时预约还没成立，用户不来属于「没约上」而非爽约。
     */
    public Set<OrderStatusEnum> noshowableStatuses() {
        return EnumSet.of(OrderStatusEnum.CONFIRMED, OrderStatusEnum.PENDING_SERVICE_FORM,
            OrderStatusEnum.READY);
    }

    /**
     * 可被标定过号的状态集合：人已到达但错过叫号窗口。
     * 与爽约的取值刻意重叠（都是「预约成立后没接上」），区别只在于触发来源与后续策略：
     * 爽约要进限制名单，过号不惩罚用户而是重排或引导改约。
     */
    public Set<OrderStatusEnum> passableStatuses() {
        return EnumSet.of(OrderStatusEnum.PROVIDER_CONFIRMED, OrderStatusEnum.CONFIRMED,
            OrderStatusEnum.PENDING_SERVICE_FORM, OrderStatusEnum.READY);
    }

    /**
     * 管理员重开的落点。
     * 20261007-chenweihua：这是全状态机唯一的逆向操作，必须单独开一个方法而不是塞进
     * {@link #landOn}——{@code landOn} 开头就把终态一律拒了，若在这里放行，
     * 后续任何人加动作都可能顺手让终态复活。独立方法 + 强制写原因（应用层约束），
     * 才能让「谁把这张作废单救回来了」永远可追溯。
     *
     * @param current 当前状态
     * @return 重开后的状态（回到 submitted 重新走流程）；过号态重开回原状态
     */
    public OrderStatusEnum reopenTarget(OrderStatusEnum current) {
        if (!current.isTerminal() && current != OrderStatusEnum.PASSED) {
            return null;
        }
        return OrderStatusEnum.SUBMITTED;
    }

    /**
     * 短路推进：从起点起，跨过所有被关闭的环节，返回第一个需要停下等人的状态。
     *
     * <p>举例（会议室：needAccept=false、needDispatch=false、needProviderConfirm=false、
     * needApplicantConfirm=false、needServiceForm=false、needReview=false）：
     * SUBMIT 落在 SUBMITTED，循环连续跨过受理/派单/双确认/服务表单，停在 READY，
     * 调用方一次调用即可拿到可服务状态。
     */
    private OrderStatusEnum autoAdvance(OrderStatusEnum start, ServiceFlowConfig flow) {
        OrderStatusEnum cur = start;
        for (int round = 0; round < MAX_ADVANCE_ROUNDS; round++) {
            OrderStatusEnum next = switch (cur) {
                case SUBMITTED -> flow.isNeedAccept() ? null : OrderStatusEnum.ACCEPTED;
                case ACCEPTED -> flow.isNeedDispatch() ? null : OrderStatusEnum.ASSIGNED;
                case ASSIGNED -> flow.isNeedProviderConfirm() ? null : OrderStatusEnum.PROVIDER_CONFIRMED;
                case PROVIDER_CONFIRMED -> flow.isNeedApplicantConfirm() ? null : OrderStatusEnum.CONFIRMED;
                // 预约成立即定去向：要么停在待填表单，要么直接可服务。
                // 这里不能停在 CONFIRMED——它是 CONFIRM 的结果态而非等待态，停留会造成死等。
                case CONFIRMED -> flow.isNeedServiceForm()
                    ? OrderStatusEnum.PENDING_SERVICE_FORM : OrderStatusEnum.READY;
                // 服务结束跳结果确认：直接进评价段（评价开着）或归档（评价也关）
                case FINISHED -> flow.isNeedResultConfirm() ? null
                    : (flow.isNeedReview() ? OrderStatusEnum.RESULT_CONFIRMED : OrderStatusEnum.COMPLETED);
                case RESULT_CONFIRMED -> flow.isNeedReview() ? null : OrderStatusEnum.COMPLETED;
                default -> null;
            };
            if (next == null) {
                return cur;
            }
            cur = next;
        }
        log.warn("环节开关组合异常，推进轮数用尽，停在状态 {}", cur.getCode());
        return cur;
    }

    /**
     * 提交后的落点：需缴费先走待支付态，未付超时的定时任务会把它转取消。
     *
     * @param needPay       服务是否配置了支付
     * @param needApproval  是否需上级审批（审批在受理前插入，不占步骤号，此处仅落 submitted）
     */
    public OrderStatusEnum submitTarget(boolean needPay) {
        return needPay ? OrderStatusEnum.PENDING_PAYMENT : OrderStatusEnum.SUBMITTED;
    }

    /**
     * 从指定状态起做短路推进（对外暴露版）。
     * 20261007-chenweihua：下单是唯一「落点不由动作决定」的流转——它要先看 need_pay 决定去
     * 待支付还是待受理，再看 need_approval 决定要不要停下等审批，最后才谈开关短路。
     * 把推进链单独开一个出口，是为了让这段判断留在应用层（它依赖支付与审批这两个
     * 不属于状态机的业务事实），而「跨过哪些环节」这条规则仍然只有本类一个实现。
     *
     * @param start 起点状态
     * @param flow  服务环节开关
     * @return 第一个需要停下等人的状态
     */
    public OrderStatusEnum advance(OrderStatusEnum start, ServiceFlowConfig flow) {
        return autoAdvance(start, flow);
    }

    /**
     * 可取消的状态集合。
     * 20261007-chenweihua：只允许「尚未开始履约」的状态取消。已 SERVICING 说明服务已发生，
     * 提前终止是另一套业务语义（走变更记录而非取消），故不在此列。
     */
    public Set<OrderStatusEnum> cancellableStatuses() {
        return EnumSet.of(OrderStatusEnum.DRAFT, OrderStatusEnum.SUBMITTED,
            OrderStatusEnum.PENDING_PAYMENT, OrderStatusEnum.ACCEPTED, OrderStatusEnum.ASSIGNED,
            OrderStatusEnum.PROVIDER_CONFIRMED, OrderStatusEnum.CONFIRMED,
            OrderStatusEnum.PENDING_SERVICE_FORM, OrderStatusEnum.READY);
    }

    /**
     * 可改约的状态集合：已预约成功且尚未开始服务。
     * 含 PENDING_SERVICE_FORM —— 此时改时间不影响已填内容；若同时改资源，
     * 表单中与资源相关的字段可能失效，由应用层按 reschedule_fields 是否含 resource 决定是否放行。
     */
    public Set<OrderStatusEnum> reschedulableStatuses() {
        return EnumSet.of(OrderStatusEnum.ASSIGNED, OrderStatusEnum.PROVIDER_CONFIRMED,
            OrderStatusEnum.CONFIRMED, OrderStatusEnum.PENDING_SERVICE_FORM, OrderStatusEnum.READY);
    }

    /**
     * 可签到的状态集合：预约成立后到服务开始前。
     * ASSIGNED/PROVIDER_CONFIRMED 不在其中：那时预约还没成立（可能改派或被拒），
     * 提前签到没有意义。
     */
    public Set<OrderStatusEnum> checkinableStatuses() {
        return EnumSet.of(OrderStatusEnum.CONFIRMED, OrderStatusEnum.READY);
    }

    /** 流转动作。领域内部枚举，不外泄给接口层。 */
    public enum Action {
        SUBMIT, PAY, APPROVE, ACCEPT, DISPATCH, PROVIDER_CONFIRM, APPLICANT_CONFIRM,
        SUBMIT_SERVICE_FORM, START, FINISH, CONFIRM_RESULT, REVIEW, CHECKIN,
        // P3 运行域补充：异常终态流转与「只改内容不改进度」的动作
        RESCHEDULE, TRANSFER, CANCEL, REJECT, PROVIDER_REJECT, NOSHOW, PASSED, EXPIRE
    }
}