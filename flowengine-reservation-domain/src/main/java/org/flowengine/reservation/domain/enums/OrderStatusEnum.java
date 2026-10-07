package org.flowengine.reservation.domain.enums;

import java.util.Arrays;
import java.util.Optional;

/**
 * 预约单状态枚举（18 态）
 * 20261007-chenweihua：依据功能方案 §5.1 定义。
 *
 * <p>设计取舍：
 * <ul>
 *   <li>状态码与前端字典 {@code rsv_order_status} 一一对应，不另造中文态名，避免两边口径漂移；</li>
 *   <li>mainChain 标出主链状态（true）与异常终态（false）。异常终态无后继迁移，
 *       唯一例外是管理员「重开」，由 {@code OrderStateMachine#reopen} 单独放行并强制留轨迹；</li>
 *   <li>terminal 表示流程正常走完（completed）与已作废（cancelled/rejected/noshow/expired），
 *       二者都要停止一切定时催办，区别在于是否计入履约率统计。</li>
 * </ul>
 */
public enum OrderStatusEnum {

    /** S0 草稿：申请单已创建未提交 */
    DRAFT("draft", true, false, 0),
    /** S1 已提交，待受理 */
    SUBMITTED("submitted", true, false, 1),
    /** S2 已受理，待派单 */
    ACCEPTED("accepted", true, false, 2),
    /** S3 已派单，待受约人确认 */
    ASSIGNED("assigned", true, false, 3),
    /** S4 受约人已确认，待申请人确认 */
    PROVIDER_CONFIRMED("provider_confirmed", true, false, 4),
    /** S5 预约成立，待填服务表单 */
    CONFIRMED("confirmed", true, false, 5),
    /** S6 待填写服务表单 */
    PENDING_SERVICE_FORM("pending_service_form", true, false, 6),
    /** S7 待服务开始 */
    READY("ready", true, false, 7),
    /** S8 服务中 */
    SERVICING("servicing", true, false, 8),
    /** S9 服务已结束，待结果确认 */
    FINISHED("finished", true, false, 9),
    /** S10 结果已确认，待评价 */
    RESULT_CONFIRMED("result_confirmed", true, false, 10),
    /** S11 已评价，归档（正常终态） */
    COMPLETED("completed", false, true, 11),

    /** SP 待支付：仅 need_pay=1 时出现；超时未付自动取消 */
    PENDING_PAYMENT("pending_payment", true, false, 1),

    /** E1 已取消（含取消退费） */
    CANCELLED("cancelled", false, true, -1),
    /** E2 已驳回 */
    REJECTED("rejected", false, true, -1),
    /** E3 爽约：超过签到窗口未到达 */
    NOSHOW("noshow", false, true, -1),
    /** E4 已过期：超过时限未流转 */
    EXPIRED("expired", false, true, -1),
    /** E5 过号：已到达但错过叫号/签到窗口。与爽约区分，可按策略重排或改约 */
    PASSED("passed", false, false, -1);

    private final String code;
    /** 主链状态为 true，异常态为 false */
    private final boolean mainChain;
    /** 终态为 true：停止一切定时催办 */
    private final boolean terminal;
    /** 十步步骤号，异常态为 -1 */
    private final int stepNo;

    OrderStatusEnum(String code, boolean mainChain, boolean terminal, int stepNo) {
        this.code = code;
        this.mainChain = mainChain;
        this.terminal = terminal;
        this.stepNo = stepNo;
    }

    public String getCode() {
        return code;
    }

    public boolean isMainChain() {
        return mainChain;
    }

    public boolean isTerminal() {
        return terminal;
    }

    public int getStepNo() {
        return stepNo;
    }

    public static Optional<OrderStatusEnum> ofCode(String code) {
        return Arrays.stream(values()).filter(s -> s.code.equals(code)).findFirst();
    }
}