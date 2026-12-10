package org.flowengine.workflow.domain.service;

import org.flowengine.common.core.exception.ErrorCode;

/**
 * 工作流异常码定义 - 与jiusysResultMsgUtil完全对齐
 *
 * <p>实现统一错误码契约 {@link ErrorCode}（ADR-0007 §2）。本枚举原本就有
 * getCode/getMessage，故只是声明实现，码值与方法体一字未改，零行为变更。
 */
public enum WorkflowErrorCode implements ErrorCode {

    SUCCESS("0", "成功"),
    SYS_ERROR("010000", "服务器抛出异常"),
    REQUEST_FAIL("010001", "请求失败"),
    PARAM_ERROR("010002", "参数错误"),
    NO_DATA("010003", "数据不存在"),
    SET_STEP_USER_FAIL("010004", "设置步骤经办人失败"),
    FLOW_NOT_EXIST("010005", "流程不存在"),
    FILE_ID_NOT_EXIST("010099", "流程不存在"),
    UPDATE_STEP_FAIL("010006", "更新步骤失败"),
    FAVORITE_PROCESS_FAIL("010007", "收藏失败"),
    GET_FLOW_STEP_LIST_FAIL("010008", "获取流程步骤失败"),
    GET_FLOW_STEP_LIST_NOT_EXIST("010009", "流程步骤未配置表单"),
    FLOW_START_FAIL("010010", "流程发起失败"),
    FLOW_TASK_NOT_EXIST("010011", "流程任务不存在或已被处理"),
    FLOW_GET_NEXT_STEP_FAIL("010012", "获取可操作步骤失败"),
    FLOW_TASK_ID_NULL("010013", "流程任务ID为空"),
    FLOW_INST_NEXT_STEP_SPONSOR_NULL("010014", "流程实例下一步骤主办人为空"),
    FLOW_INST_NEXT_STEP_PARTICIPANTS_NULL("010015", "流程实例下一步骤经办人为空"),
    FLOW_INST_NEXT_STEP_SUBMIT_FAIL("010016", "流程实例提交失败"),
    FLOW_INST_SIGN_VERIFY_FAIL("010017", "验证会签规则失败"),
    FLOW_INST_SIGN_USER_NOT_SPONSOR("010018", "您不是主办人，不能提交流程"),
    FLOW_INST_SIGN_USER_NOT_EXIST("010019", "您不是经办人,或无权限操作"),
    FLOW_INST_SIGN_USER_BEFORE_NOT_APPROVAL("010020", "您前面还有经办人未审批，请稍后再试！"),
    FLOW_INST_SIGN_ORDER_NOT_EXIST("010021", "会签顺序无效！"),
    FLOW_INST_SIGN_USER_NOT_APPROVAL("010022", "还有经办人未审批，请稍后再试！"),
    FLOW_INST_SIGN_USER_APPROVAL_RATE_DISSATISFY("010023", "会签人员提交意见人数没有达到要求比例"),
    FLOW_INST_SIGN_USER_APPROVAL_NUM_DISSATISFY("010024", "会签人员提交意见人数没有达到要求人数"),
    FLOW_DEPLOY_ERROR("010025", "部署异常"),
    SET_STEP_FAIL("010026", "步骤设置不正确"),
    ADD_OPINION_TASK_ID_NOT_EXIST("010027", "任务已结束，不能添加意见"),
    ADD_OPINION_TASK_FAIL("010028", "添加意见失败"),
    ADD_OPINION_SCORE_TASK_FAIL("010029", "添加意见评分失败"),
    FLOW_INST_CHANGE_URGENCY_ID_NULL("010030", "流程实例ID为空"),
    FLOW_INST_CHANGE_URGENCY_URGENCY_VALUE_NULL("010031", "流程实例的紧急程度值为空"),
    FLOW_INST_UPDATE_WORK_NAME_NULL("010032", "流程名称参数为空"),
    FLOW_INST_STEP_ID_NULL("010033", "流程实例步骤ID为空"),
    FLOW_INST_TEMP_USER_ID_NULL("010034", "临时经办人为空"),
    FLOW_INST_CC_USER_ID_NULL("010035", "被抄送人为空"),
    FLOW_ID_NULL("010036", "流程ID为空"),
    FLOW_INST_DELETE_ATT_FAIL("010037", "删除附件失败"),
    FLOW_INST_HOLD_UP("010038", "流程实例被[#]挂起，请稍后再试"),
    FLOW_INST_HOLD_UP_FAIL("010039", "流程实例挂起失败"),
    FLOW_INST_GET_URGE_USER_FAIL("010040", "获取催办用户失败"),
    FLOW_INST_NOT_EXIST("010041", "流程实例不存在"),
    FLOW_INST_URGE_URL_NOT_EXIST("010042", "消息接口未配置"),
    FLOW_INST_URGE_NOT_EXIST("010043", "没有经办人可催办"),
    FLOW_INST_URGE_FAIL("010044", "催办失败"),
    FLOW_INST_DO_MSG_SEND_FAIL("010045", "发送待办信息失败"),
    FLOW_INST_CC_MSG_SEND_FAIL("010046", "发送抄送失败"),
    FLOW_INST_TEMP_USER_MSG_SEND_FAIL("010047", "发送临时用户催办失败"),
    FLOW_INST_STEP_SIGN_USER_READ("010048", "经办人已查看"),
    FLOW_INST_STEP_NOT_EXIST("010049", "步骤不存在"),
    FLOW_INST_NOT_BACK_STEP("010050", "没有可退回步骤"),
    FLOW_INST_STEP_NOT_BACK("010051", "步骤已被处理，不能退回"),
    FLOW_INST_STEP_NOT_BACK_NOT_SUBMIT_USER("010052", "您不是提交人，不能退回"),
    FLOW_DEFINE_NAME_NULL("010053", "流程名称为空"),
    FLOW_DEFINE_ID_NULL("010054", "流程ID为空"),
    FLOW_DEFINE_NAME_EXIST("010055", "流程名称已存在"),
    FLOW_INST_DELETE_FAIL("010056", "删除流程实例失败"),
    FLOW_INST_APPLY_STATUS("010057", "流程实例还在申请状态，不能转交"),
    FLOW_INST_FREE_JUMP_NOT_APPROVAL("010058", "您无权进行自由跳转！"),
    FLOW_GROUP_ID_NULL("010059", "流程分类ID为空"),
    FLOW_GROUP_DELETE_FAIL("010060", "流程分类删除失败"),
    FLOW_ENTRUST_USER_NOT_EXIST("010061", "被选择人不存在"),
    FLOW_INST_INSERT_LOG_FAIL("010062", "保存流程实例操作日志失败"),
    FLOW_INST_TIMEOUT_USER_MSG_SEND_FAIL("010063", "发送超时通知失败"),
    FLOW_INST_ATT_STEP_NO_SHOW("010064", "流程实例附件设置不可见"),
    FLOW_INST_OPINION_STEP_NO_SHOW("010065", "流程实例意见设置不可见"),
    FLOW_INST_STEP_NOT_MANAGER("010066", "您不是本步骤的成员主办人和经办人"),
    FLOW_INST_STEP_NOT_VALID_USER("010067", "不是有效经办人"),
    FLOW_INST_TEMP_USER_EXIST("010068", "经办人已存在"),
    FLOW_INST_TEMP_USER_PART_ADD_SUCCESS("010069", "临时经办人部分添加成功"),
    FLOW_INST_TEMP_USER_ADD_FAIL("010070", "临时经办人添加失败"),
    FLOW_INST_TEMP_USER_ADD_SUCCESS("010071", "临时经办人添加成功"),
    FLOW_INST_CC_USER_TO_OWNER("010072", "不能抄送给自己"),
    FLOW_INST_CC_USER_TO_DO_USER("010073", "您不能抄送给流程的经办人"),
    FLOW_INST_USER_DONE("010074", "您已经办理完成，不能再进行委托"),
    FLOW_INST_USER_NOT_SHOW("010075", "还没有轮到您办理，不能再进行委托"),
    FLOW_INST_STEP_BACK_UP_OPINION_ABLE("010076", "不允许后补意见"),
    GET_FLOW_STEP_NOT_SET_USER("010077", "流程步骤未配置经办人"),
    FLOW_INST_STEP_RELATE_DATA_PARAM_NULL("010078", "流程实例相关数据参数为空"),
    USER_NOT_EXIST("010079", "用户不存在"),
    SYS_GET_USER_TOKEN_FAIL("010080", "获取用户TOKEN失败"),
    FLOW_INST_NOT_DELETE_APPROVAL("010081", "您没有删除权限！"),
    FLOW_INST_NOT_START_APPROVAL("010082", "您没有发起权限！"),
    FLOW_INST_BUSINESS_NOT_EXIST("010083", "您的查询业务不存在！"),
    FLOW_NOT_EXTERNAL_USE("010084", "流程不能外部使用！"),
    CANCEL_FAVORITE_PROCESS_FAIL("010085", "取消收藏失败"),
    CANCEL_FAVORITE_PROCESS_DATE("010086", "选择器数据ID参数有误！"),
    FLOW_INST_GET_LOG_FAIL("010087", "获取流程日志失败");

    private final String code;
    private final String message;

    WorkflowErrorCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    @Override
    public String toString() {
        return code + "_" + message;
    }
}
