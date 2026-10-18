package org.flowengine.reservation.application.service;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.api.vo.QueueTicketVO;
import org.flowengine.reservation.api.vo.WaitingVO;
import org.flowengine.reservation.application.cmd.CheckinCmd;
import org.flowengine.reservation.application.cmd.QueueCallCmd;
import org.flowengine.reservation.application.cmd.QueuePassedCmd;
import org.flowengine.reservation.application.cmd.QueueTakeCmd;
import org.flowengine.reservation.application.cmd.WaitingJoinCmd;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.springframework.dao.DuplicateKeyException;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.domain.entity.FeRsvCheckin;
import org.flowengine.reservation.domain.entity.FeRsvCredential;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvQueueTicket;
import org.flowengine.reservation.domain.entity.FeRsvWaiting;
import org.flowengine.reservation.domain.enums.BizFormEnum;
import org.flowengine.reservation.domain.enums.OperatorRoleEnum;
import org.flowengine.reservation.domain.enums.OrderActionEnum;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.enums.PassedPolicyEnum;
import org.flowengine.reservation.domain.enums.QueueTicketStatusEnum;
import org.flowengine.reservation.domain.enums.WaitingStatusEnum;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.repository.FeRsvCheckinRepository;
import org.flowengine.reservation.domain.repository.FeRsvCredentialRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.repository.FeRsvQueueTicketRepository;
import org.flowengine.reservation.domain.repository.FeRsvWaitingRepository;
import org.flowengine.reservation.domain.service.BookingRuleValidator;
import org.flowengine.reservation.domain.service.OrderNoGenerator;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 排队与签到应用服务（P3-9 / P3-10 / P3-19）。
 * 20261007-chenweihua：承载候补队列、现场取号叫号、以及签到三个「现场感」最强的能力。
 *
 * <p><b>为什么签到与叫号放在同一个服务</b>：它们共享同一件事实——「这个人到没到现场」。
 * 签到是「到了就记」，叫号是「到了但没接上」。分开实现会让过号判定去猜签到状态，
 * 而「签到了又被叫过号」是最常见的组合，两边口径必须一致。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueueApplicationService {

    private static final DateTimeFormatter TICKET_DATE = DateTimeFormatter.ofPattern("MMdd");

    /** 单次列出队列的上限：大屏只需要看到最近这些人 */
    private static final int QUEUE_LIST_LIMIT = 200;

    private final FeRsvOrderRepository orderRepository;
    private final FeRsvCheckinRepository checkinRepository;
    private final FeRsvQueueTicketRepository queueTicketRepository;
    private final FeRsvWaitingRepository waitingRepository;
    private final org.flowengine.reservation.domain.repository.FeRsvSlotRepository slotRepository;
    private final ServiceConfigGateway serviceConfigGateway;
    private final OrderNotifySupport notifySupport;
    private final BookingRuleValidator bookingRuleValidator;
    private final OrderNoGenerator orderNoGenerator;
    private final OrderTransitionSupport transitionSupport;
    private final FeRsvCredentialRepository credentialRepository;

    // ================================================================== 签到

    /**
     * 签到。
     *
     * @param cmd 签到入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void checkin(CheckinCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        assertCheckinAllowed(order, cmd.qrToken());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        if (!OrderStateMachineHolder.checkinable(status)) {
            throw new ServiceException("当前状态不能签到，请在预约成立后、服务开始前签到");
        }
        if (checkinRepository.existsSuccess(order.getId())) {
            throw new ServiceException("您已完成签到，无需重复签到");
        }
        String mode = StringUtils.isBlank(cmd.checkinType()) ? profile.getCheckinMode() : cmd.checkinType();
        validateEvidence(mode, cmd);

        // 窗口判定：evaluateCheckinWindow 在窗口未开始时抛错，晚于窗口返回 late。
        // late 仍然记录——用户确实到了，只是晚了；直接判失败会让现场只能人工放行
        String result = bookingRuleValidator.evaluateCheckinWindow(profile, order,
            transitionSupport.now());
        FeRsvCheckin checkin = new FeRsvCheckin()
            .setOrderId(order.getId())
            .setCheckinType(mode)
            .setCheckinTime(transitionSupport.now())
            .setLocation(buildLocation(cmd))
            .setPhotoOssId(cmd.photoOssId())
            .setOperatorId(currentUserId())
            .setResult(result)
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(transitionSupport.now());
        checkinRepository.insert(checkin);

        order.setCheckinTime(checkin.getCheckinTime());
        orderRepository.update(order);
        // 签到只留痕不推进：签到成功不等于服务开始，用 transit 会把单推进到下一环节
        transitionSupport.trace(order, OrderActionEnum.CHECKIN, OperatorRoleEnum.APPLICANT,
            "late".equals(result) ? "迟到签到" : "签到成功");
        if ("late".equals(result)) {
            notifySupport.toApplicant(order, "checkin_late", "您已迟到签到，请尽快联系服务方");
        }
        log.info("签到完成 orderId={} mode={} result={}", order.getId(), mode, result);
    }

    // ================================================================== 候补

    /**
     * 加入候补。
     *
     * @param cmd 候补入参
     * @return 候补条目
     */
    @Transactional(rollbackFor = Exception.class)
    public WaitingVO joinWaiting(WaitingJoinCmd cmd) {
        if (cmd == null || cmd.slotId() == null) {
            throw new ServiceException("请选择要候补的时段");
        }
        Long userId = currentUserId();
        if (userId == null) {
            throw new ServiceException("请登录后再加入候补");
        }
        Long serviceId = resolveServiceIdBySlot(cmd.slotId());
        ServiceBookingProfile profile = requireProfile(serviceId);
        bookingRuleValidator.validateWaitlistJoinable(profile,
            waitingRepository.countBySlotAndUser(cmd.slotId(), userId) > 0);

        // 20261007-chenweihua：候补序号在时段级互斥锁内取。「前面还有几位」是用户决定
        // 「要不要等」的直接依据，两人拿到同一序号会让这个数字算错。
        // 加锁顺序与 takeTicket 无交叉（各自只取一把锁），不存在死锁。
        waitingRepository.lockSeq(cmd.slotId());
        int seq = waitingRepository.nextSeq(cmd.slotId());

        FeRsvWaiting waiting = new FeRsvWaiting()
            .setServiceId(serviceId)
            .setResourceId(cmd.resourceId())
            .setSlotId(cmd.slotId())
            .setUserId(userId)
            .setDeptId(currentDeptId())
            .setSeq(seq)
            .setStatus(WaitingStatusEnum.WAITING.getCode())
            .setNotifyCount(0)
            .setDelFlag("0")
            .setCreateBy(userId)
            .setCreateTime(transitionSupport.now());
        waitingRepository.insert(waiting);
        return toWaitingVO(waiting, profile);
    }

    /**
     * 候补列表（某时段）。
     *
     * @param slotId 时段主键
     * @return 候补条目
     */
    public List<WaitingVO> listWaiting(Long slotId) {
        List<FeRsvWaiting> queue = waitingRepository.listWaitingBySlot(slotId);
        ServiceBookingProfile profile = serviceConfigGateway.load(resolveServiceIdBySlot(slotId));
        List<WaitingVO> rows = new ArrayList<>(queue.size());
        int ahead = 0;
        for (FeRsvWaiting waiting : queue) {
            WaitingVO vo = toWaitingVO(waiting, profile);
            vo.setAheadCount(ahead++);
            rows.add(vo);
        }
        return rows;
    }

    // ================================================================== 取号叫号

    /**
     * 现场取号。
     *
     * @param cmd 取号入参
     * @return 票号
     */
    @Transactional(rollbackFor = Exception.class)
    public String takeTicket(QueueTakeCmd cmd) {
        FeRsvOrder order;
        if (cmd.orderId() != null) {
            order = requireOrder(cmd.orderId());
            if (queueTicketRepository.selectByOrder(order.getId()) != null) {
                throw new ServiceException("该预约已取号，请勿重复取号");
            }
        } else {
            // 未预约者现场取号：代建草稿单。用草稿而不是正式单，
            // 是为了不占用库存也不触发派单——他还没选时段，只是排队等窗口
            order = createWalkInDraft(cmd);
        }
        String queueType = StringUtils.isBlank(cmd.queueType()) ? "default" : cmd.queueType();
        // 20261007-chenweihua：先取队列级互斥锁，再算序号。「算序号」与「插入」必须在同一把锁内，
        // 否则并发取号会算出同一序号，而 ticket_no 上有唯一索引 uk_rsv_queue_no，
        // 撞上就是一个数据库约束错（用户看到 500）。
        // 锁是事务级的，随本方法的事务提交自动释放，不需要手工解锁，也不会泄漏到下一个请求。
        queueTicketRepository.lockSeq(queueType);
        String ticketNo = nextTicketNo(queueType);
        FeRsvQueueTicket ticket = new FeRsvQueueTicket()
            .setTicketNo(ticketNo)
            .setBizForm(order.getBizForm())
            .setOrderId(order.getId())
            .setResourceId(cmd.resourceId())
            .setQueueType(queueType)
            .setCallCount(0)
            .setStatus(QueueTicketStatusEnum.WAITING.getCode())
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(transitionSupport.now());
        queueTicketRepository.insert(ticket);
        log.info("取号成功 ticketNo={} orderId={} queue={}", ticketNo, order.getId(), queueType);
        return ticketNo;
    }

    /**
     * 叫号。
     *
     * @param cmd 叫号入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void call(QueueCallCmd cmd) {
        FeRsvQueueTicket ticket = requireTicket(cmd.ticketNo());
        String current = ticket.getStatus();
        if (!QueueTicketStatusEnum.WAITING.getCode().equals(current)) {
            throw new ServiceException("该票当前状态为「" + statusLabel(current) + "」，无法叫号");
        }
        int rows = queueTicketRepository.updateStatus(ticket.getId(), current,
            QueueTicketStatusEnum.CALLING.getCode(), cmd.windowId());
        if (rows == 0) {
            // 条件更新为 0：另一个窗口刚把这张票叫走了。必须报出来，
            // 否则两个窗口会同时对着同一个人喊号，现场立刻混乱
            throw new ServiceException("该票已被其他窗口叫号，请刷新队列");
        }
        ticket.setStatus(QueueTicketStatusEnum.CALLING.getCode())
            .setWindowId(cmd.windowId())
            .setCalledTime(transitionSupport.now())
            .setCallCount((ticket.getCallCount() == null ? 0 : ticket.getCallCount()) + 1);
        queueTicketRepository.update(ticket);
        log.info("叫号 ticketNo={} window={}", cmd.ticketNo(), cmd.windowId());
    }

    /**
     * 过号处理。
     *
     * @param cmd 过号入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void passed(QueuePassedCmd cmd) {
        FeRsvQueueTicket ticket = requireTicket(cmd.ticketNo());
        String policy = StringUtils.isBlank(cmd.passedPolicy()) ? PassedPolicyEnum.REQUEUE.getCode()
            : cmd.passedPolicy();
        switch (policy) {
            case "requeue" -> {
                // 重排末位：票号不变，状态回到等待，重新排到队尾。
                // 不换票号是因为用户手上、大屏上都还是这个号，换号会让他以为自己的票作废了
                ticket.setStatus(QueueTicketStatusEnum.WAITING.getCode())
                    .setPassedPolicy(policy)
                    .setCalledTime(null);
                queueTicketRepository.update(ticket);
            }
            case "void" -> {
                ticket.setStatus(QueueTicketStatusEnum.PASSED.getCode()).setPassedPolicy(policy);
                queueTicketRepository.update(ticket);
                markOrderPassed(ticket);
            }
            case "reschedule" -> {
                ticket.setStatus(QueueTicketStatusEnum.PASSED.getCode()).setPassedPolicy(policy);
                queueTicketRepository.update(ticket);
                markOrderPassed(ticket);
                notifySupport.toApplicant(orderRepository.selectById(ticket.getOrderId()), "passed",
                    "您已过号，请重新预约或联系现场工作人员");
            }
            default -> throw new ServiceException("未知的过号处理策略：" + policy);
        }
        log.info("过号处理 ticketNo={} policy={}", cmd.ticketNo(), policy);
    }

    /**
     * 队列列表（大屏）。
     *
     * @param queueType 队列类型，可空
     * @return 队列中的票
     */
    public List<QueueTicketVO> queueList(String queueType) {
        List<String> statuses = List.of(QueueTicketStatusEnum.WAITING.getCode(),
            QueueTicketStatusEnum.CALLING.getCode(), QueueTicketStatusEnum.PASSED.getCode());
        List<FeRsvQueueTicket> tickets = queueTicketRepository.listQueue(queueType, statuses,
            QUEUE_LIST_LIMIT);
        List<QueueTicketVO> rows = new ArrayList<>(tickets.size());
        for (FeRsvQueueTicket ticket : tickets) {
            rows.add(toTicketVO(ticket));
        }
        return rows;
    }

    // ================================================================== 内部

    private void validateEvidence(String mode, CheckinCmd cmd) {
        switch (StringUtils.isBlank(mode) ? "qrcode" : mode) {
            case "qrcode", "code" -> {
                if (StringUtils.isBlank(cmd.qrToken())) {
                    // 扫码/核销码签到没有令牌就等于没有取证，直接放行会让「签到」变成随便点一下
                    throw new ServiceException("请出示有效凭证后再签到");
                }
            }
            case "location" -> {
                if (cmd.lat() == null || cmd.lng() == null) {
                    throw new ServiceException("定位签到需要提供位置信息");
                }
                if (cmd.lat() < -90 || cmd.lat() > 90 || cmd.lng() < -180 || cmd.lng() > 180) {
                    throw new ServiceException("位置信息不合法，请检查定位权限");
                }
            }
            case "manual" -> {
                if (cmd.photoOssId() == null && StringUtils.isBlank(cmd.location())) {
                    throw new ServiceException("人工代签必须上传现场照片或填写说明");
                }
            }
            default -> throw new ServiceException("不支持的签到方式：" + mode);
        }
    }

    private String buildLocation(CheckinCmd cmd) {
        if (cmd.lat() == null || cmd.lng() == null) {
            return cmd.location();
        }
        // 坐标单独存一份结构化文本：围栏判定与轨迹回放都要读它，
        // 埋在原始 JSON 里会让每次判定都要先解析一次
        return "{\"lat\":" + cmd.lat() + ",\"lng\":" + cmd.lng() + "}";
    }

    private FeRsvOrder createWalkInDraft(QueueTakeCmd cmd) {
        if (cmd.serviceId() == null) {
            throw new ServiceException("现场取号需要指定服务");
        }
        ServiceBookingProfile profile = requireProfile(cmd.serviceId());
        BizFormEnum bizForm = profile.getBizForm() == null ? BizFormEnum.BOOKING : profile.getBizForm();
        LocalDateTime now = transitionSupport.now();
        FeRsvOrder order = new FeRsvOrder()
            // 20261007-chenweihua：首插带当日种子（含软删行），不能写死 0——重启后本地序列归零会
            // 撞 order_no 唯一索引，且 PG 事务撞键即中止，下方 catch 里的补查在 PG 上拿不到（25P02）。
            .setOrderNo(orderNoGenerator.next(profile.getOrderNoPrefix(),
                orderRepository.maxSeqCreatedSince(now.toLocalDate().atStartOfDay())))
            .setServiceId(cmd.serviceId())
            .setBizForm(bizForm.getCode())
            .setPortalId(profile.getPortalId())
            .setServiceNameSnapshot(profile.getServiceName())
            .setServiceType(profile.getServiceType())
            .setApplicantUserId(currentUserId())
            .setApplicantDeptId(currentDeptId())
            .setApplicantType("employee")
            .setQuantity(1)
            .setStatus(OrderStatusEnum.DRAFT.getCode())
            .setCurrentStep(OrderStatusEnum.DRAFT.getStepNo())
            .setPriority("P3")
            .setSource("queue")
            .setVersion(0)
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(now);
        try {
            orderRepository.insert(order);
        } catch (DuplicateKeyException e) {
            // 与 OrderApplicationService.insertOrderWithRetry 同理：序列重置撞 order_no 唯一索引时重生成一次
            order.setOrderNo(orderNoGenerator.next(profile.getOrderNoPrefix(),
                orderRepository.maxSeqCreatedSince(now.toLocalDate().atStartOfDay())));
            orderRepository.insert(order);
        }
        return order;
    }

    /**
     * 生成票号。
     * 20261007-chenweihua：格式 {@code 队列字母 + MMdd + 3 位序号}，如 {@code A1007001}。
     * 带日期是为了让票号跨天不重号——大屏与窗口会同时出现昨天的遗留票，
     * 不带日期就会出现「两张 001 同时在队列里」。
     */
    private String nextTicketNo(String queueType) {
        String prefix = StringUtils.isBlank(queueType) ? "A"
            : queueType.substring(0, 1).toUpperCase();
        // 20261007-chenweihua：序号取「当天该队列已发多少张」的计数，不再用
        // listQueue(...).size()。后者有两处硬伤：listQueue 有 200 条上限，
        // 当天第 201 张票开始序号回落、与已有票号重复（ticket_no 上有唯一索引，取号会直接报错）；
        // 而且它把整行数据拉回来只为取个数。
        // 时刻统一取自 transitionSupport，避免「日期用系统时钟、起始点用另一个时钟」导致跨天错位
        LocalDateTime now = transitionSupport.now();
        int seq = queueTicketRepository.countSince(queueType, now.toLocalDate().atStartOfDay()) + 1;
        return String.format("%s%s%03d", prefix, now.format(TICKET_DATE), seq);
    }

    private void markOrderPassed(FeRsvQueueTicket ticket) {
        if (ticket.getOrderId() == null) {
            return;
        }
        FeRsvOrder order = orderRepository.selectById(ticket.getOrderId());
        if (order == null) {
            return;
        }
        ServiceBookingProfile profile = serviceConfigGateway.load(order.getServiceId());
        if (profile == null) {
            return;
        }
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        if (!OrderStateMachineHolder.passable(status)) {
            // 已服务/已取消的单不因过号被改成 PASSED：那会把已完成的服务抹掉
            log.info("订单 {} 状态 {} 不接受过号标记，跳过", order.getId(), status.getCode());
            return;
        }
        transitionSupport.transit(order, org.flowengine.reservation.domain.service.OrderStateMachine.Action.PASSED,
            profile.getFlowConfig(), OrderActionEnum.MARK_PASSED, OperatorRoleEnum.SYSTEM, "现场过号");
    }

    private WaitingVO toWaitingVO(FeRsvWaiting waiting, ServiceBookingProfile profile) {
        WaitingVO vo = new WaitingVO();
        vo.setId(String.valueOf(waiting.getId()));
        vo.setSlotId(String.valueOf(waiting.getSlotId()));
        vo.setResourceId(waiting.getResourceId() == null ? null : String.valueOf(waiting.getResourceId()));
        vo.setSeq(waiting.getSeq());
        vo.setStatus(waiting.getStatus());
        vo.setOfferExpireTime(waiting.getOfferExpireTime());
        vo.setOrderId(waiting.getOrderId() == null ? null : String.valueOf(waiting.getOrderId()));
        if (profile != null && waiting.getOfferExpireTime() != null) {
            log.debug("候补 {} 递补确认截止 {}", waiting.getId(), waiting.getOfferExpireTime());
        }
        return vo;
    }

    private QueueTicketVO toTicketVO(FeRsvQueueTicket ticket) {
        QueueTicketVO vo = new QueueTicketVO();
        vo.setId(String.valueOf(ticket.getId()));
        vo.setTicketNo(ticket.getTicketNo());
        vo.setOrderId(ticket.getOrderId() == null ? null : String.valueOf(ticket.getOrderId()));
        vo.setQueueType(ticket.getQueueType());
        vo.setWindowId(ticket.getWindowId() == null ? null : String.valueOf(ticket.getWindowId()));
        vo.setCallCount(ticket.getCallCount());
        vo.setStatus(ticket.getStatus());
        vo.setStatusLabel(statusLabel(ticket.getStatus()));
        vo.setCreateTime(ticket.getCreateTime());
        return vo;
    }

    private String statusLabel(String status) {
        if (status == null) {
            return null;
        }
        for (QueueTicketStatusEnum item : QueueTicketStatusEnum.values()) {
            if (item.getCode().equals(status)) {
                return item.getLabel();
            }
        }
        return status;
    }

    private Long resolveServiceIdBySlot(Long slotId) {
        if (slotId == null) {
            return null;
        }
        // 候补按时段进入，服务由时段反查。用配置域的时段仓储而不是直读库存 Mapper，
        // 是为了让「时段属于哪个服务」这条知识只存在于配置域
        org.flowengine.reservation.domain.entity.FeRsvSlot slot = slotRepository.selectById(slotId);
        if (slot == null) {
            throw new ServiceException("时段不存在或已下架");
        }
        return slot.getServiceId();
    }

    private FeRsvQueueTicket requireTicket(String ticketNo) {
        if (StringUtils.isBlank(ticketNo)) {
            throw new ServiceException("票号不能为空");
        }
        FeRsvQueueTicket ticket = queueTicketRepository.selectByTicketNo(ticketNo.trim());
        if (ticket == null) {
            throw new ServiceException("票号不存在：" + ticketNo);
        }
        return ticket;
    }

    /**
     * 签到归属校验：申请人本人、持管理权限（查询/受理）的工作人员代签放行；
     * 扫码模式下，qrToken 命中本单凭证静态令牌/动态令牌也视为持证人本人。
     * 防止仅凭 orderId + 非空 qrToken 给他人预约单签到。
     */
    private void assertCheckinAllowed(FeRsvOrder order, String qrToken) {
        Long userId = currentUserId();
        boolean privileged = LoginHelper.isSuperAdmin()
                || StpUtil.hasPermission("reservation:order:query")
                || StpUtil.hasPermission("reservation:order:approval");
        if (privileged) {
            return;
        }
        if (userId != null && userId.equals(order.getApplicantUserId())) {
            return;
        }
        if (StringUtils.isNotBlank(qrToken)) {
            FeRsvCredential c = credentialRepository.selectByOrder(order.getId());
            if (c != null && (qrToken.equals(c.getToken()) || qrToken.equals(c.getDynamicToken()))) {
                return;
            }
        }
        throw new ServiceException("只能为本人预约单签到");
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

    private Long currentDeptId() {
        try {
            return org.flowengine.common.satoken.utils.LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 状态集合的只读出口。
     * 20261007-chenweihua：签到与过号的可执行状态由状态机定义（它是唯一判定入口），
     * 但状态机的实例是无状态纯计算对象，此处直接 new 一个来读集合，
     * 避免为了读两个常量集合把状态机注入成依赖（注入会让人以为这里也在做流转）。
     */
    private static final class OrderStateMachineHolder {
        private static final org.flowengine.reservation.domain.service.OrderStateMachine MACHINE =
            new org.flowengine.reservation.domain.service.OrderStateMachine();

        private OrderStateMachineHolder() {
        }

        static boolean checkinable(OrderStatusEnum status) {
            return MACHINE.checkinableStatuses().contains(status);
        }

        static boolean passable(OrderStatusEnum status) {
            return MACHINE.passableStatuses().contains(status);
        }
    }
}
