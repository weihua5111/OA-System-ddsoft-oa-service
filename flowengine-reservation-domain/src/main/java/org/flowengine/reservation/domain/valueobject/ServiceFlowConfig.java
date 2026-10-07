package org.flowengine.reservation.domain.valueobject;

import lombok.Getter;

/**
 * 服务环节开关值对象（九项）
 * 20261007-chenweihua：依据功能方案 §4.4/§5.5 定义，是「一套内核跑五种业务」的核心。
 *
 * <p>九项开关决定了状态机在流转时<b>跳过哪些步骤</b>，而不是在业务代码里写 if 分支。
 * 例如会议室预约 needServiceForm=false、needReview=false，状态从 CONFIRMED 直接到 READY；
 * 工单 needApplicantConfirm=false，派单完即 CONFIRMED。
 *
 * <p>不可变：开关来自服务配置，创建后不允许在流转中途改动，否则同一单前后规则不一致
 * 会导致轨迹无法解释。需要改配置只能改服务定义，新建单才生效。
 */
@Getter
public final class ServiceFlowConfig {

    private final boolean needAccept;
    private final boolean needDispatch;
    private final boolean needProviderConfirm;
    private final boolean needApplicantConfirm;
    private final boolean needServiceForm;
    private final boolean needStart;
    private final boolean needFinish;
    private final boolean needResultConfirm;
    private final boolean needReview;

    public ServiceFlowConfig(boolean needAccept, boolean needDispatch, boolean needProviderConfirm,
                             boolean needApplicantConfirm, boolean needServiceForm, boolean needStart,
                             boolean needFinish, boolean needResultConfirm, boolean needReview) {
        this.needAccept = needAccept;
        this.needDispatch = needDispatch;
        this.needProviderConfirm = needProviderConfirm;
        this.needApplicantConfirm = needApplicantConfirm;
        this.needServiceForm = needServiceForm;
        this.needStart = needStart;
        this.needFinish = needFinish;
        this.needResultConfirm = needResultConfirm;
        this.needReview = needReview;
    }

    /**
     * 全开默认值：走完整十步闭环（对外服务默认口径）。
     * 20261007-chenweihua：不用「全关」做默认值——全关会让单据提交后直接跳到归档，
     * 属于危险状态，配置缺失时宁可多走几步。
     */
    public static ServiceFlowConfig allEnabled() {
        return new ServiceFlowConfig(true, true, true, true, true, true, true, true, true);
    }

    /**
     * 按数据库 char(1) 字段解析。
     * 20261007-chenweihua：'1' 视为开启、'0' 视为关闭，null 与其他值按关闭处理。
     * 存量脏数据（null）不应让流程卡住，按关闭能让链路继续走到终点。
     */
    public static ServiceFlowConfig of(String accept, String dispatch, String providerConfirm,
                                       String applicantConfirm, String serviceForm, String start,
                                       String finish, String resultConfirm, String review) {
        return new ServiceFlowConfig(isOn(accept), isOn(dispatch), isOn(providerConfirm),
            isOn(applicantConfirm), isOn(serviceForm), isOn(start), isOn(finish),
            isOn(resultConfirm), isOn(review));
    }

    private static boolean isOn(String flag) {
        return "1".equals(flag);
    }
}