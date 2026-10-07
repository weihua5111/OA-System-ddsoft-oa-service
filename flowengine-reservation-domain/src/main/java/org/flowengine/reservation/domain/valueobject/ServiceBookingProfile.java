package org.flowengine.reservation.domain.valueobject;

import lombok.Builder;
import lombok.Getter;
import org.flowengine.reservation.domain.enums.BizFormEnum;
import org.flowengine.reservation.domain.enums.DataScopeEnum;

import java.util.List;

/**
 * 服务可约性配置（运行域视角）。
 * 20261007-chenweihua：运行域不关心服务长什么样，只关心「这一单能不能约、约了之后怎么走」。
 * 本对象就是这条边界——由配置域装配好交给运行域，运行域不读 fe_rsv_service 的任何字段。
 *
 * <p><b>为什么整包传而不是每次现查一个字段</b>：下单校验要连着读十几项配置（提前期、取消时限、
 * 改约规则、库存上限、签到窗口……），逐字段远程取会把一次下单放大成十几次查询，
 * 且中途配置变更会让同一次校验前后口径不一致。
 *
 * <p>本对象是<b>下单瞬间的快照源</b>，不是活引用：服务配置后来改了，已生成的订单不受影响。
 */
@Getter
@Builder(toBuilder = true)
public final class ServiceBookingProfile {

    private final Long serviceId;
    private final String serviceName;
    private final BizFormEnum bizForm;
    private final Long portalId;
    private final Long sceneId;

    /** 库存语义 person/asset/virtual */
    private final String serviceType;

    /** 数据权限模式，台账与列表查询按它注入过滤 */
    private final DataScopeEnum dataScope;

    /** none/manual/auto */
    private final String dispatchMode;

    /** 单号前缀，门户 default_config.noPrefix 优先，其次形态默认 */
    private final String orderNoPrefix;

    /** 九项环节开关，状态机短路的唯一依据 */
    private final ServiceFlowConfig flowConfig;

    // ===== 可约性 =====

    /** 最早可约提前分钟数（Lead Time） */
    private final int leadTimeMin;

    /** 最多可提前预约的天数 */
    private final int bookWindowDays;

    /** 单笔最多可约份数 */
    private final int quantityMax;

    private final int maxPerUserDay;
    private final int maxPerUserWeek;
    private final int maxPendingPerUser;

    // ===== 取消与改约 =====

    /** 距服务开始多少分钟前可取消 */
    private final int cancelBeforeMinutes;

    private final boolean allowReschedule;

    /** 可改字段集合 time/resource/content/quantity */
    private final List<String> rescheduleFields;

    private final int rescheduleDeadlineMin;
    private final int rescheduleLimit;

    // ===== 签到与爽约 =====

    private final boolean checkinEnabled;
    private final String checkinMode;
    private final int checkinBeforeMin;
    private final int checkinAfterMin;

    private final int noshowLimit;
    private final int noshowPeriodDays;
    private final int blacklistDays;
    private final boolean blacklistEnabled;

    /** 过号处理策略 requeue/void/reschedule */
    private final String passedPolicy;

    // ===== 候补 =====

    private final boolean waitlistEnabled;

    /** 递补确认时限（分钟） */
    private final int waitlistConfirmMin;

    // ===== 支付与凭证 =====

    private final boolean needApproval;
    private final boolean needPay;
    private final java.math.BigDecimal payAmount;
    private final String credentialType;
    private final boolean autoIssueCredential;

    /** 受约人确认时可否改时间/改人 */
    private final boolean hostCanModify;

    /**
     * 全默认档：仅在配置域尚未就绪或数据缺失时由本地兜底实现返回。
     * 20261007-chenweihua：口径取「全环节开启 + 规则宽松」，
     * 宁可让流程多走几步被人拦下，也不要因为默认关闭把该审批、该确认的环节悄悄跳过去。
     */
    public static ServiceBookingProfile fallback(Long serviceId, BizFormEnum bizForm) {
        return ServiceBookingProfile.builder()
            .serviceId(serviceId)
            .serviceName("未配置服务")
            .bizForm(bizForm)
            .serviceType("person")
            .dataScope(DataScopeEnum.SERVICE)
            .dispatchMode("none")
            .orderNoPrefix(bizForm.getOrderNoPrefix())
            .flowConfig(ServiceFlowConfig.allEnabled())
            .leadTimeMin(0)
            .bookWindowDays(30)
            .quantityMax(1)
            .cancelBeforeMinutes(60)
            .allowReschedule(true)
            .rescheduleFields(List.of("time", "resource"))
            .rescheduleDeadlineMin(120)
            .rescheduleLimit(1)
            .checkinEnabled(true)
            .checkinMode("qrcode")
            .checkinBeforeMin(30)
            .checkinAfterMin(15)
            .noshowLimit(3)
            .noshowPeriodDays(90)
            .blacklistDays(180)
            .blacklistEnabled(true)
            .passedPolicy("requeue")
            .waitlistEnabled(true)
            .waitlistConfirmMin(15)
            .needApproval(false)
            .needPay(false)
            .payAmount(java.math.BigDecimal.ZERO)
            .credentialType("service_voucher")
            .autoIssueCredential(false)
            .hostCanModify(false)
            .build();
    }
}
