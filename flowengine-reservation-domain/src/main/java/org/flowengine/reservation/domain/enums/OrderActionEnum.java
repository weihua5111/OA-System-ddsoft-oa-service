package org.flowengine.reservation.domain.enums;

/**
 * 订单流转动作枚举（24 个）
 * 20261007-chenweihua：依据功能方案 §5.2/§5.3 定义。
 *
 * <p>动作与状态分离：同一动作在主链上可能有多个合法前态（取决于哪些 need_* 开关关闭），
 * 具体判定交给 {@code OrderStateMachine}，本枚举只做动作名与角色归口。
 */
public enum OrderActionEnum {

    SUBMIT("submit", "提交申请", OperatorRoleEnum.APPLICANT),
    PAY("pay", "支付", OperatorRoleEnum.APPLICANT),
    APPROVE("approve", "审批通过", OperatorRoleEnum.ADMIN),
    REJECT_APPROVAL("reject_approval", "审批驳回", OperatorRoleEnum.ADMIN),
    ACCEPT("accept", "受理", OperatorRoleEnum.DISPATCHER),
    REJECT("reject", "驳回", OperatorRoleEnum.DISPATCHER),
    DISPATCH("dispatch", "派单", OperatorRoleEnum.DISPATCHER),
    PROVIDER_CONFIRM("provider_confirm", "受约人确认", OperatorRoleEnum.PROVIDER),
    PROVIDER_REJECT("provider_reject", "受约人拒单", OperatorRoleEnum.PROVIDER),
    APPLICANT_CONFIRM("applicant_confirm", "申请人确认", OperatorRoleEnum.APPLICANT),
    SUBMIT_SERVICE_FORM("service_form", "提交服务表单", OperatorRoleEnum.PROVIDER),
    START("start", "服务开始", OperatorRoleEnum.PROVIDER),
    FINISH("finish", "服务结束", OperatorRoleEnum.PROVIDER),
    CONFIRM_RESULT("result", "结果确认", OperatorRoleEnum.APPLICANT),
    REVIEW("review", "提交评价", OperatorRoleEnum.APPLICANT),
    CANCEL("cancel", "取消", OperatorRoleEnum.APPLICANT),
    RESCHEDULE("reschedule", "改约", OperatorRoleEnum.APPLICANT),
    CHECKIN("checkin", "签到", OperatorRoleEnum.APPLICANT),
    // 20261007-chenweihua（P3 补充）：转派与重开是运行域必需的两个动作。
    // 转派由派单员主动发起，与「受约人拒单后重派」的统计口径不同，故独立成动作；
    // 重开是全状态机唯一的逆向操作，必须能与普通流转区分开留痕。
    TRANSFER("transfer", "转派", OperatorRoleEnum.DISPATCHER),
    // 20261007-chenweihua（P3-12）：催办是「不改变状态的内容动作」——
    // 它只把待办催一次并留痕，状态与待办状态都不变。独立成动作是为了让
    // 「这张单被催过几次、谁催的」能从轨迹里直接数出来，而不是靠待办表上的
    // urge_count 一个裸数字（那个数字既没有时间也没有操作人）。
    URGE("urge", "催办", OperatorRoleEnum.DISPATCHER),
    REOPEN("reopen", "重开", OperatorRoleEnum.ADMIN),
    MARK_NOSHOW("noshow", "标记爽约", OperatorRoleEnum.SYSTEM),
    MARK_PASSED("passed", "标记过号", OperatorRoleEnum.SYSTEM),
    MARK_EXPIRED("expire", "标记过期", OperatorRoleEnum.SYSTEM);

    private final String code;
    private final String label;
    private final OperatorRoleEnum role;

    OrderActionEnum(String code, String label, OperatorRoleEnum role) {
        this.code = code;
        this.label = label;
        this.role = role;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 动作的默认执行角色，用于轨迹留痕与越权判定 */
    public OperatorRoleEnum getRole() {
        return role;
    }
}