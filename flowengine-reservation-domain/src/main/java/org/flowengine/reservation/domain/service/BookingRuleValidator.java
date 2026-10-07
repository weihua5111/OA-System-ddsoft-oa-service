package org.flowengine.reservation.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.exception.ReservationDomainException;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 预约规则校验（领域服务）。
 * 20261007-chenweihua：把「能不能约、能不能取消、能不能改约、能不能签到」四组判断
 * 收在一个纯计算类里，不注入任何仓储——需要的计数（今日已约、在途单量、改约次数）
 * 由应用层查好传进来。
 *
 * <p><b>为什么坚持纯函数</b>：这些规则是运营最常改的东西（提前期从 0 改成 30 分钟、
 * 取消时限从 60 分钟改成 2 小时），必须能被单测逐一钉住。
 * 一旦类里注入了仓储，测试就得起容器或写 mock，规则边界的组合会多到没人愿意补测试，
 * 而这类规则写错的后果是「用户约不上又不知道为什么」，线上极难定位。
 *
 * <p>所有异常都用 {@link ReservationDomainException} 或 ServiceException 抛中文 message：
 * message 会原样透出到前端 toast，必须是用户看得懂的话。
 */
public class BookingRuleValidator {

    /**
     * 判定「可约」时的最小提前量容差（秒）。
     * 20261007-chenweihua：用户点提交到服务端处理之间有几秒延迟，
     * 若严格按 {@code startTime - leadTime >= now} 判定，刚好卡在边界上的时段会被判成不可约，
     * 表现为「明明还有余量却提示已过期」。留 5 秒容差把这个抖动吃掉。
     */
    private static final long LEAD_TIME_TOLERANCE_SECONDS = 5L;

    /**
     * 校验下单可约性（提前期、预约窗口、份数上限）。
     *
     * @param profile   服务可约档案
     * @param startTime 服务开始时间
     * @param quantity  预约份数
     * @param now       当前时间，显式传入便于单测
     */
    public void validateBookable(ServiceBookingProfile profile, LocalDateTime startTime, int quantity,
                                 LocalDateTime now) {
        if (startTime == null) {
            throw new ServiceException("请选择预约时段");
        }
        if (quantity <= 0) {
            throw new ServiceException("预约份数必须大于 0");
        }
        if (quantity > profile.getQuantityMax()) {
            throw new ServiceException("单次最多预约 " + profile.getQuantityMax() + " 份");
        }
        LocalDateTime earliest = now.plusMinutes(profile.getLeadTimeMin())
            .minusSeconds(LEAD_TIME_TOLERANCE_SECONDS);
        if (startTime.isBefore(earliest)) {
            throw new ServiceException("该时段距现在不足 " + profile.getLeadTimeMin() + " 分钟，无法预约");
        }
        LocalDateTime latest = now.plusDays(profile.getBookWindowDays());
        if (startTime.isAfter(latest)) {
            throw new ServiceException("最多只能预约 " + profile.getBookWindowDays() + " 天内的时段");
        }
    }

    /**
     * 校验用户的预约频次上限。
     *
     * @param profile      服务可约档案
     * @param todayCount   今日已约单量
     * @param weekCount    本周已约单量
     * @param pendingCount 进行中的单量
     */
    public void validateQuota(ServiceBookingProfile profile, long todayCount, long weekCount,
                              long pendingCount) {
        if (profile.getMaxPerUserDay() > 0 && todayCount >= profile.getMaxPerUserDay()) {
            throw new ServiceException("今日预约已达上限（" + profile.getMaxPerUserDay() + " 单）");
        }
        if (profile.getMaxPerUserWeek() > 0 && weekCount >= profile.getMaxPerUserWeek()) {
            throw new ServiceException("本周预约已达上限（" + profile.getMaxPerUserWeek() + " 单）");
        }
        if (profile.getMaxPendingPerUser() > 0 && pendingCount >= profile.getMaxPendingPerUser()) {
            throw new ServiceException("您有 " + pendingCount + " 个预约正在进行中，请先处理后再预约");
        }
    }

    /**
     * 校验能否取消。
     *
     * @param profile 服务可约档案
     * @param order   订单
     * @param now     当前时间
     */
    public void validateCancelable(ServiceBookingProfile profile, FeRsvOrder order, LocalDateTime now) {
        LocalDateTime start = order.getStartTime();
        if (start == null) {
            // 未指定时刻的号源类预约（DATE_ONLY）没有取消时限可言，一律允许
            return;
        }
        long minutesToStart = Duration.between(now, start).toMinutes();
        if (minutesToStart < profile.getCancelBeforeMinutes()) {
            throw new ServiceException("距服务开始不足 " + profile.getCancelBeforeMinutes()
                + " 分钟，无法取消，请联系服务方处理");
        }
    }

    /**
     * 校验能否改约。
     *
     * @param profile         服务可约档案
     * @param order           订单
     * @param changedFields   本次要改的字段集合（time/resource/content/quantity）
     * @param rescheduleCount 该单已改约次数
     * @param now             当前时间
     */
    public void validateReschedulable(ServiceBookingProfile profile, FeRsvOrder order,
                                      List<String> changedFields, long rescheduleCount, LocalDateTime now) {
        if (!profile.isAllowReschedule()) {
            throw new ServiceException("该服务不支持改约，请取消后重新预约");
        }
        if (rescheduleCount >= profile.getRescheduleLimit()) {
            throw new ServiceException("该预约已改约 " + rescheduleCount + " 次，不能再次改约");
        }
        if (changedFields != null && !changedFields.isEmpty()
            && !profile.getRescheduleFields().containsAll(changedFields)) {
            // 只报不允许改的字段，不报「改约失败」这种无用信息——
            // 用户需要知道的是「时间可以改但资源不能改」
            throw new ServiceException("该服务不允许修改：" + describeDisallowedFields(profile, changedFields));
        }
        LocalDateTime start = order.getStartTime();
        if (start == null) {
            return;
        }
        long minutesToStart = Duration.between(now, start).toMinutes();
        if (minutesToStart < profile.getRescheduleDeadlineMin()) {
            throw new ServiceException("距服务开始不足 " + profile.getRescheduleDeadlineMin()
                + " 分钟，无法改约");
        }
    }

    /**
     * 校验签到时间窗。
     * 20261007-chenweihua：窗口 = [开始 - checkin_before_min, 开始 + checkin_after_min]。
     * 超过后窗只能走「迟到补签」，由应用层按规则决定是否允许，本方法只回答窗口内/外。
     *
     * @param profile 服务可约档案
     * @param order   订单
     * @param now     当前时间
     * @return 签到结果码：success 窗口内 / late 晚于窗口但在容忍内 / failed 完全在窗口外
     */
    public String evaluateCheckinWindow(ServiceBookingProfile profile, FeRsvOrder order,
                                        LocalDateTime now) {
        if (!profile.isCheckinEnabled()) {
            // 服务未开启签到时不判窗口，直接算成功——
            // 报 failed 会让「不需要签到的服务」在前端显示签到失败的红字
            return "success";
        }
        LocalDateTime start = order.getStartTime();
        if (start == null) {
            return "success";
        }
        LocalDateTime open = start.minusMinutes(profile.getCheckinBeforeMin());
        LocalDateTime close = start.plusMinutes(profile.getCheckinAfterMin());
        if (now.isBefore(open)) {
            throw new ServiceException("签到尚未开始，请在服务开始前 "
                + profile.getCheckinBeforeMin() + " 分钟内签到");
        }
        if (now.isAfter(close)) {
            return "late";
        }
        return "success";
    }

    /**
     * 校验限制名单。
     *
     * @param profile      服务可约档案
     * @param activeCount  生效中的限制条数
     */
    public void validateBlacklist(ServiceBookingProfile profile, long activeCount) {
        if (!profile.isBlacklistEnabled() || activeCount <= 0) {
            return;
        }
        throw new ServiceException("您当前处于预约限制期，暂时无法预约该服务，请联系管理员");
    }

    /**
     * 校验候补资格。
     *
     * @param profile        服务可约档案
     * @param alreadyWaiting 是否已在候补队列
     */
    public void validateWaitlistJoinable(ServiceBookingProfile profile, boolean alreadyWaiting) {
        if (!profile.isWaitlistEnabled()) {
            throw new ServiceException("该服务不支持候补，请选择其他时段");
        }
        if (alreadyWaiting) {
            throw new ServiceException("您已在该时段的候补队列中，请耐心等待通知");
        }
    }

    /** 找出请求里不被允许修改的字段，用于给出可读报错 */
    private String describeDisallowedFields(ServiceBookingProfile profile, List<String> changedFields) {
        StringBuilder sb = new StringBuilder();
        for (String field : changedFields) {
            if (!profile.getRescheduleFields().contains(field)) {
                if (sb.length() > 0) {
                    sb.append("、");
                }
                sb.append(fieldLabel(field));
            }
        }
        return sb.length() == 0 ? "未知字段" : sb.toString();
    }

    /** 字段码转中文，报错文案里不能出现 time/resource 这类给开发看的词 */
    private String fieldLabel(String field) {
        return switch (field) {
            case "time" -> "时间";
            case "resource" -> "服务人员/资源";
            case "content" -> "申请内容";
            case "quantity" -> "数量";
            default -> field;
        };
    }
}
