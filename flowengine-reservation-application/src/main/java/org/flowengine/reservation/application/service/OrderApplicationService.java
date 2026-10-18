package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.reservation.api.vo.OrderDetailVO;
import org.flowengine.reservation.api.vo.RecurringSubmitResultVO;
import org.flowengine.reservation.api.vo.OrderVO;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.cmd.DispatchTransferCmd;
import org.flowengine.reservation.application.cmd.OrderAcceptCmd;
import org.flowengine.reservation.application.cmd.OrderApprovalCmd;
import org.flowengine.reservation.application.cmd.OrderCancelCmd;
import org.flowengine.reservation.application.cmd.OrderConfirmCmd;
import org.flowengine.reservation.application.cmd.OrderRescheduleCmd;
import org.flowengine.reservation.application.cmd.OrderSubmitCmd;
import org.flowengine.reservation.application.cmd.PayRefundCmd;
import org.flowengine.reservation.application.cmd.RecurringSubmitCmd;
import org.flowengine.reservation.application.service.PayApplicationService;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.application.support.OrderVoAssembler;
import org.flowengine.reservation.application.support.ProviderNameSupport;
import org.flowengine.reservation.application.support.ReservationDataScopeResolver;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderChange;
import org.flowengine.reservation.domain.entity.FeRsvOrderConfirm;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.entity.FeRsvOrderDispatch;
import org.flowengine.reservation.domain.entity.FeRsvOrderResource;
import org.flowengine.reservation.domain.entity.FeRsvOrderSlot;
import org.flowengine.reservation.domain.entity.FeRsvOrderTask;
import org.flowengine.reservation.domain.entity.FeRsvWaiting;
import org.flowengine.reservation.domain.enums.ApplicantTypeEnum;
import org.flowengine.reservation.domain.enums.BizFormEnum;
import org.flowengine.reservation.domain.enums.OperatorRoleEnum;
import org.flowengine.reservation.domain.enums.OrderActionEnum;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.gateway.CredentialGateway;
import org.flowengine.reservation.domain.gateway.ResourceQueryGateway;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.gateway.SlotInventoryGateway;
import org.flowengine.reservation.domain.repository.DeptScopeRepository;
import org.flowengine.reservation.domain.repository.FeRsvBlacklistRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderDispatchRepository;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderTraceRepository;
import org.flowengine.reservation.domain.repository.FeRsvWaitingRepository;
import org.flowengine.reservation.domain.service.BookingRuleValidator;
import org.flowengine.reservation.domain.service.OrderNoGenerator;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.DataScopeFilter;
import org.flowengine.reservation.domain.valueobject.OrderPageQuery;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.flowengine.reservation.domain.valueobject.SlotReservation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 预约单应用服务（P3 运行域主入口）。
 * 20261007-chenweihua：承载「提交 → 受理 → 派单 → 双确认 → 服务 → 结果 → 评价」这条主链，
 * 以及取消 / 改约 / 审批 / 转派 / 重开五条支链。
 *
 * <p><b>本类只做三件事</b>：
 * <ol>
 *   <li><b>取数与组装</b>：把请求体与配置域读到的档案组装成领域实体；</li>
 *   <li><b>编排领域服务</b>：规则判定交给 {@link BookingRuleValidator}，
 *       目标状态交给 {@link OrderStateMachine}，库存交给 {@link SlotInventoryGateway}；</li>
 *   <li><b>事务边界</b>：本类的公开方法即事务边界，内部私有方法不标 {@code @Transactional}。</li>
 * </ol>
 * 本类<b>不写任何 if 判状态</b>——所有状态判断都收敛在状态机与 {@link OrderTransitionSupport}，
 * 这是「状态机是唯一判定入口」这条约定在代码上的落点。
 *
 * <p><b>为什么下单要在事务里先插单再占库存</b>：占位接口需要 orderId 做库存流水归属，
 * 而雪花 ID 由插入时生成。同一事务内先插后占，占位失败会整单回滚，
 * 不会留下「有单没占位」或「占了位没单」的中间态。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderApplicationService {

    /**
     * 计入配额的有效单状态。
     * 20261007-chenweihua：不含终态（取消/驳回/爽约/过期/已完成）——用户取消掉一单后
     * 应当能立刻再约，若把已取消单也算进「今日已约」，用户会看到「今日已达上限」
     * 却找不到是哪一单占的额度。
     */
    private static final List<String> QUOTA_STATUSES = List.of("draft", "submitted", "accepted",
        "assigned", "provider_confirmed", "confirmed", "pending_service_form", "ready", "servicing",
        "finished", "result_confirmed", "pending_payment");

    /** 在途状态：受约人手上还没结束的单，用于「进行中上限」与派单负载 */
    private static final List<String> IN_FLIGHT_STATUSES = List.of("accepted", "assigned",
        "provider_confirmed", "confirmed", "pending_service_form", "ready", "servicing");

    /** 默认优先级：多数形态不配优先级规则，按「中」起步 */
    private static final String DEFAULT_PRIORITY = "P3";

    /**
     * 受约人工作台四 Tab。
     * 20261007-chenweihua：这四个 Tab 语义是「我现在该做什么」，属个人待办，
     * 必须按当前登录人过滤；派单员三 Tab（pending_accept/pending_dispatch/sla_warn）
     * 是岗位待办，靠部门数据权限划范围，不在此列。
     */
    private static final Set<String> PROVIDER_TABS = Set.of(
        "pending_confirm", "pending_service", "serving", "finished");

    /** 受约人确认待办的任务类型（与 DispatchApplicationService 派单写待办一致） */
    private static final String DISPATCH_TASK_TYPE = "confirm";
    private static final String TASK_STATUS_PENDING = "pending";

    private final FeRsvOrderRepository orderRepository;
    private final FeRsvOrderTraceRepository traceRepository;
    private final FeRsvOrderDispatchRepository dispatchRepository;
    private final FeRsvBlacklistRepository blacklistRepository;
    private final FeRsvWaitingRepository waitingRepository;
    private final ServiceConfigGateway serviceConfigGateway;
    private final SlotInventoryGateway slotInventoryGateway;
    private final CredentialGateway credentialGateway;
    private final ResourceQueryGateway resourceQueryGateway;
    private final OrderNotifySupport notifySupport;
    private final ProviderNameSupport providerNameSupport;
    private final OrderTransitionSupport transitionSupport;
    private final OrderStateMachine stateMachine;
    private final OrderNoGenerator orderNoGenerator;
    private final BookingRuleValidator bookingRuleValidator;
    private final OrderVoAssembler voAssembler;
    private final ReservationDataScopeResolver dataScopeResolver;
    private final DeptScopeRepository deptScopeRepository;
    private final FeRsvFormDefRepository formDefRepository;

    /**
     * 20261007-chenweihua 审计修复：周期预约的「跳过冲突」需要每期独立事务（见 submitIsolated）。
     * 通过 @Lazy 自注入拿到本类代理，保证 REQUIRES_NEW 传播真实生效；
     * 直接 this.submitIsolated() 调用绕过代理，传播行为不会改变。
     */
    @Autowired
    @Lazy
    private OrderApplicationService self;

    /**
     * 退费在支付子域（PayApplicationService）里，它反过来依赖本类做取消——
     * 用 @Lazy 打破循环依赖，只在已支付单取消时才走这一条。
     */
    @Autowired
    @Lazy
    private PayApplicationService payApplicationService;

    // ================================================================== 下单

    /**
     * 提交预约申请。
     *
     * @param cmd 下单入参
     * @return 订单主键（字符串，防雪花精度丢失）
     */
    @Transactional(rollbackFor = Exception.class)
    public String submit(OrderSubmitCmd cmd) {
        if (cmd == null || cmd.serviceId() == null) {
            throw new ServiceException("服务不能为空");
        }
        ServiceBookingProfile profile = requireProfile(cmd.serviceId());
        LocalDateTime now = transitionSupport.now();
        Long userId = currentUserId();
        int quantity = cmd.quantity() == null || cmd.quantity() <= 0 ? 1 : cmd.quantity();

        // 顺序：先黑名单再配额再可约性。先拦「这个人本身不能约」，
        // 让他看到的第一个错误就是真实原因，而不是先被「今日已达上限」误导
        bookingRuleValidator.validateBlacklist(profile,
            blacklistRepository.countActive(userId, cmd.applicantPhone(), cmd.serviceId(), now));
        bookingRuleValidator.validateQuota(profile, todayCount(userId), weekCount(userId),
            pendingCount(userId));
        bookingRuleValidator.validateBookable(profile, cmd.startTime(), quantity, now);

        List<Long> slotIds = resolveSlotIds(cmd);
        List<Long> resourceIds = cmd.resourceIds() == null ? List.of() : cmd.resourceIds();
        // P3-2：用户自己指定了受约人时不走派单，也就绕过了派单里那道排休过滤
        // （DispatchApplicationService#loadCandidates），必须在这里补上，
        // 否则单能建、钱能付，到人休假那天才发现没人来。
        validateResourcesAvailable(resourceIds, cmd.startTime(), cmd.endTime());
        FeRsvOrder order = buildOrder(cmd, profile, quantity, slotIds, resourceIds);
        insertOrderWithRetry(order, profile.getOrderNoPrefix());

        // 子表与库存：任一失败都整单回滚
        orderRepository.insertSlots(buildSlotRows(order, cmd, slotIds, quantity));
        orderRepository.insertResources(buildResourceRows(order, resourceIds));
        slotInventoryGateway.reserve(order.getId(), toReservations(slotIds, quantity));

        OrderStatusEnum landed = transitOnSubmit(order, profile);
        afterOrderCreated(order, profile, landed, "提交预约申请");
        log.info("预约单已创建 orderNo={} service={} status={}", order.getOrderNo(),
            order.getServiceId(), landed.getCode());
        return String.valueOf(order.getId());
    }

    /**
     * 独立事务提交单期预约：仅供周期预约「跳过冲突」模式使用。
     * REQUIRES_NEW 挂起外层事务，本方法内的任何失败只回滚自己这一期，
     * 不影响外层循环里已成功的其他期次。
     */
    @Transactional(rollbackFor = Exception.class, propagation = Propagation.REQUIRES_NEW)
    public String submitIsolated(OrderSubmitCmd cmd) {
        return submit(cmd);
    }

    /**
     * 提交周期预约（生成一串子单）。
     * 20261007-chenweihua：父单只作分组容器，不占库存、不参与流转，故直接落在 draft 且永不推进；
     * 列表查询里会被排除（见仓储的 notInSql 条件），因此不会污染「我的预约」。
     *
     * @param cmd 周期预约入参
     * @return 成功子单列表 + 被跳过期次及原因
     */
    @Transactional(rollbackFor = Exception.class)
    public RecurringSubmitResultVO submitRecurring(RecurringSubmitCmd cmd) {
        if (cmd == null || cmd.serviceId() == null) {
            throw new ServiceException("服务不能为空");
        }
        if (cmd.startDate() == null) {
            throw new ServiceException("请选择首次预约日期");
        }
        ServiceBookingProfile profile = requireProfile(cmd.serviceId());
        List<LocalDate> dates = expandRecurringDates(cmd);
        if (dates.isEmpty()) {
            throw new ServiceException("按当前重复规则没有生成任何期次，请检查频率与日期设置");
        }
        Long userId = currentUserId();
        int quantity = cmd.quantity() == null || cmd.quantity() <= 0 ? 1 : cmd.quantity();
        // 20261007 深审修复：文档 P3-4 明确「能约几期算几期」，默认改为跳过冲突；
        // 调用方传 false 时保留整批失败语义。
        boolean skipConflict = cmd.skipConflict() == null || cmd.skipConflict();

        // P3-4：父单是这批子单唯一的分组依据。此前整条链路从不创建父单，
        // 生成的是一堆互不相识的散单——用户没法「一次性取消整个周期」，
        // 运营也没法按周期统计，而仓储的 listByParent 与列表查询里
        // 「排除父单」的条件早就写好了，缺的只是建这一行。
        Long parentOrderId = createRecurringParent(cmd, profile, userId, quantity);

        List<String> childIds = new ArrayList<>(dates.size());
        List<RecurringSubmitResultVO.Skipped> skippedItems = new ArrayList<>();
        for (LocalDate date : dates) {
            try {
                OrderSubmitCmd child = new OrderSubmitCmd(cmd.serviceId(), null, cmd.slotId(), null,
                    null, date.atStartOfDay(), null, quantity, cmd.applyData(), null, null, null, "portal");
                // 20261007-chenweihua 审计修复：跳过冲突模式下每期必须独立事务。
                // 原实现与外层共用一个物理事务，某期在「库存已扣、状态未落」的写库后阶段抛错
                // 被 catch 后继续，已执行的数据不会回滚——会产生扣了库存却无单（或无库存的 draft 残单）。
                // 独立事务让被跳过的期次干净回滚，成功的期次照常成立。
                String childId = skipConflict ? self.submitIsolated(child) : submit(child);
                linkChildToParent(childId, parentOrderId);
                childIds.add(childId);
            } catch (ServiceException e) {
                // 冲突期次的处理口径由调用方决定：能约几期算几期（默认）还是整批失败（skipConflict=false）。
                if (!skipConflict) {
                    throw new ServiceException("第 " + date + " 期预约失败：" + e.getMessage());
                }
                skippedItems.add(new RecurringSubmitResultVO.Skipped(date.toString(), e.getMessage()));
                log.info("周期预约跳过冲突期次 date={} 原因={}", date, e.getMessage());
            }
        }
        if (childIds.isEmpty()) {
            throw new ServiceException("所有期次都未能约上，请调整时间或选择其他时段");
        }
        log.info("周期预约完成 service={} 成功 {} 期 跳过 {} 期", cmd.serviceId(), childIds.size(), skippedItems.size());
        return new RecurringSubmitResultVO(String.valueOf(parentOrderId), childIds, skippedItems);
    }

    // ================================================================== 查询

    /**
     * 分页查订单（台账 / 我的预约共用）。
     * 20261007-chenweihua：数据权限由本方法覆盖式注入，不采信调用方传来的值——
     * 让 Controller 决定数据范围，等于把越权风险交给每个新加的接口，
     * 而只要有一处忘了传就静默变成全量可见。
     *
     * @param query    查询条件（dataScope 会被覆盖）
     * @param pageNum  页码，从 1 开始
     * @param pageSize 每页条数
     * @return 分页结果
     */
    public PageResultVO<OrderVO> page(OrderPageQuery query, int pageNum, int pageSize) {
        int page = Math.max(pageNum, 1);
        int size = pageSize < 1 ? 20 : Math.min(pageSize, 200);
        OrderPageQuery effective = query == null
            ? OrderPageQuery.builder().build() : query;
        OrderPageQuery scoped = effective.toBuilder()
            .dataScope(effective.getRelatedUserId() != null
                ? dataScopeResolver.resolveForSelf() : dataScopeResolver.resolveForAdminList())
            .build();
        PageResult<FeRsvOrder> result = orderRepository.selectPage(scoped, page, size);
        List<OrderVO> rows = new ArrayList<>(result.getRows().size());
        for (FeRsvOrder order : result.getRows()) {
            rows.add(voAssembler.toVO(order));
        }
        return PageResultVO.of(rows, result.getTotal(), page, size);
    }

    /**
     * 订单详情。
     *
     * @param id 订单主键
     * @return 详情（进度 + 轨迹 + 动作 + 表单快照 + 履约）
     */
    public OrderDetailVO detail(Long id) {
        FeRsvOrder order = requireOrder(id);
        assertVisible(order);
        ServiceBookingProfile profile = serviceConfigGateway.load(order.getServiceId());
        OrderDetailVO detail = voAssembler.toDetail(order, profile);
        // 20261007-chenweihua：原实现是 detail.setDeptName(null)，等于把「申请人部门」这一栏
        // 永远置空。订单只存 applicant_dept_id，这里按 ID 换名字。
        // 查不到（部门已删）时保持 null，前端显示为空而不是显示一个部门 ID
        detail.setDeptName(deptScopeRepository.deptName(order.getApplicantDeptId()));
        return detail;
    }

    // ================================================================== 支链

    /**
     * 取消预约。
     *
     * @param cmd 取消入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(OrderCancelCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        bookingRuleValidator.validateCancelable(profile, order, transitionSupport.now());

        String reason = joinReason(cmd.cancelType(), cmd.reason());
        // 先落取消原因再流转：理由同 OrderTransitionSupport 的「落库成功后才改内存」——
        // 若先流转成功再写原因时失败，轨迹里会留下一条没有原因的取消，事后无法解释
        order.setCancelType(cmd.cancelType())
            .setCancelReason(reason)
            .setCancelTime(transitionSupport.now())
            .setCancelBy(currentUserId());
        orderRepository.update(order);

        OperatorRoleEnum role = isApplicant(order) ? OperatorRoleEnum.APPLICANT : OperatorRoleEnum.ADMIN;
        transitionSupport.transit(order, OrderStateMachine.Action.CANCEL, profile.getFlowConfig(),
            OrderActionEnum.CANCEL, role, reason);

        releaseSlots(order, "取消释放");
        recordChange(order, "cancel", null, null, null, null, reason);
        credentialGateway.revoke(order.getId(), "订单已取消");
        notifySupport.toApplicant(order, "cancelled", "您的预约已取消：" + order.getOrderNo());
        promoteWaiting(order, profile);
        // 文档 P3-7：已支付单取消必须触发退费。此时订单已到终态，
        // refund 内部会跳过再次取消，只做「原流水置 refunded + 记退费流水 + 改 pay_status」
        if ("paid".equals(order.getPayStatus())) {
            payApplicationService.refund(new PayRefundCmd(order.getId(), null, reason));
        }
    }

    /**
     * 改约。
     *
     * @param cmd 改约入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void reschedule(OrderRescheduleCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        long rescheduled = traceRepository.countChange(order.getId(), "reschedule");
        bookingRuleValidator.validateReschedulable(profile, order, cmd.changedFields(), rescheduled,
            transitionSupport.now());

        LocalDateTime oldStart = order.getStartTime();
        LocalDateTime oldEnd = order.getEndTime();
        Long oldResource = order.getResourceId();

        // 库存：先释放旧时段再占新时段。顺序不能反——反了会在「新时段满」时
        // 把旧时段也占着不放，用户既改不成也退不掉
        boolean timeChanged = cmd.newSlotId() != null || cmd.newStartTime() != null;
        if (timeChanged) {
            releaseSlots(order, "改约释放旧时段");
        }
        applyReschedule(order, cmd, profile);
        orderRepository.update(order);
        if (timeChanged) {
            orderRepository.deleteSlots(order.getId());
            orderRepository.insertSlots(buildSlotRowsFromOrder(order));
            slotInventoryGateway.reserve(order.getId(),
                toReservations(order.getSlotId() == null ? List.of() : List.of(order.getSlotId()),
                    order.getQuantity() == null ? 1 : order.getQuantity()));
        }

        transitionSupport.trace(order, OrderActionEnum.RESCHEDULE, OperatorRoleEnum.APPLICANT,
            StringUtils.isBlank(cmd.reason()) ? "改约" : cmd.reason());
        recordChange(order, "reschedule", oldStart, oldEnd, order.getStartTime(), order.getEndTime(),
            cmd.reason());
        if (oldResource != null && !oldResource.equals(order.getResourceId())) {
            recordProviderChange(order, oldResource, order.getResourceId());
        }
        credentialGateway.reissue(order.getId(), profile.getCredentialType(), "改约后重签凭证");
        notifySupport.toApplicant(order, "rescheduled", "您的预约时间已变更：" + order.getOrderNo());
    }

    /**
     * 审批（内置轻量审批，非流程引擎）。
     *
     * @param cmd 审批入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void approval(OrderApprovalCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        if (!profile.isNeedApproval()) {
            throw new ServiceException("该服务无需审批");
        }
        if (cmd.approved() == null) {
            throw new ServiceException("请选择审批结果");
        }
        if (!Boolean.TRUE.equals(cmd.approved()) && StringUtils.isBlank(cmd.comment())) {
            // 驳回必须给意见：没有意见的驳回让申请人无从修改，只能反复追问
            throw new ServiceException("驳回时必须填写审批意见");
        }
        order.setApprovalStatus(Boolean.TRUE.equals(cmd.approved()) ? "approved" : "rejected")
            .setApprovalOpinion(cmd.comment());
        orderRepository.update(order);

        OrderActionEnum action = Boolean.TRUE.equals(cmd.approved())
            ? OrderActionEnum.APPROVE : OrderActionEnum.REJECT_APPROVAL;
        if (Boolean.TRUE.equals(cmd.approved())) {
            transitionSupport.transit(order, OrderStateMachine.Action.APPROVE, profile.getFlowConfig(),
                action, OperatorRoleEnum.ADMIN, cmd.comment());
        } else {
            transitionSupport.transit(order, OrderStateMachine.Action.REJECT, profile.getFlowConfig(),
                action, OperatorRoleEnum.ADMIN, cmd.comment());
            releaseSlots(order, "审批驳回释放");
            credentialGateway.revoke(order.getId(), "审批未通过");
        }
        notifySupport.toApplicant(order, "approval", "您的预约审批结果已更新：" + order.getOrderNo());
    }

    /**
     * 受理 / 受理驳回（submitted → accepted / rejected）。
     * 20261009-audit 补齐：验收清单 §4 要求受理动作（第246/259行），状态机也有
     * Action.ACCEPT/REJECT，但此前没有任何接口能触发，前端收不到落点，属接口未实现缺口。
     * 受理通过后面向后续环节（派单/受约确认…）自动流转；驳回时释放库存并作废凭证，
     * 与审批驳回到 rejected 的处置保持一致。
     *
     * @param cmd 受理入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void accept(OrderAcceptCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        if (cmd.accepted() == null) {
            throw new ServiceException("请选择受理结果");
        }
        boolean ok = Boolean.TRUE.equals(cmd.accepted());
        if (!ok && StringUtils.isBlank(cmd.comment())) {
            throw new ServiceException("驳回时必须填写受理意见");
        }
        OrderActionEnum action = ok ? OrderActionEnum.ACCEPT : OrderActionEnum.REJECT;
        OrderStatusEnum landed = transitionSupport.transit(order,
            ok ? OrderStateMachine.Action.ACCEPT : OrderStateMachine.Action.REJECT,
            profile.getFlowConfig(), action, OperatorRoleEnum.DISPATCHER, cmd.comment());
        if (!ok) {
            releaseSlots(order, "受理驳回释放");
            credentialGateway.revoke(order.getId(), "受理未通过");
        }
        notifySupport.toApplicant(order,
            ok ? "accepted" : "rejected",
            (ok ? "您的预约已受理，当前状态：" : "您的预约被驳回（" + cmd.comment() + "），当前状态：")
                + landed.getCode() + "，" + order.getOrderNo());
    }

    /**
     * 确认（受约人确认 / 申请人确认 / 结果确认三处共用）。
     *
     * @param cmd 确认入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(OrderConfirmCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        OrderStatusEnum status = transitionSupport.parseStatus(order.getStatus());
        String type = StringUtils.isNotBlank(cmd.confirmType())
            ? cmd.confirmType() : inferConfirmType(status);
        if (type == null) {
            throw new ServiceException("当前状态不支持确认操作，请刷新后查看最新进度");
        }
        boolean accepted = cmd.accepted() == null || Boolean.TRUE.equals(cmd.accepted());
        switch (type) {
            case "provider" -> confirmProvider(order, profile, cmd, accepted);
            case "applicant" -> confirmApplicant(order, profile, cmd, accepted);
            case "result" -> confirmResult(order, profile, cmd, accepted);
            default -> throw new ServiceException("未知的确认类型：" + type);
        }
    }

    /**
     * 转派（派单员主动把受约人换掉）。
     *
     * @param cmd 转派入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void transfer(DispatchTransferCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        Long newUserId = cmd.toUserId() == null ? order.getAssigneeUserId() : cmd.toUserId();
        if (newUserId == null) {
            throw new ServiceException("请选择转派给谁");
        }
        Long oldUserId = order.getAssigneeUserId();
        FeRsvOrderDispatch pending = dispatchRepository.selectPendingDispatch(order.getId());
        if (pending != null) {
            pending.setAcceptStatus("transferred")
                .setRejectReason(StringUtils.isBlank(cmd.reason()) ? "转派" : cmd.reason());
            dispatchRepository.updateDispatch(pending);
        }
        order.setAssigneeUserId(newUserId).setResourceId(cmd.resourceId())
            // 20261007-chenweihua：写姓名而不是 String.valueOf(newUserId)，
            // 否则前端「受约人」一栏显示成数字 ID
            .setProviderNameSnapshot(
                providerNameSupport.resolve(order.getServiceId(), cmd.resourceId(), newUserId));
        orderRepository.update(order);
        recordChange(order, "transfer", null, null, null, null, cmd.reason());
        recordProviderChange(order, oldUserId, newUserId);
        transitionSupport.trace(order, OrderActionEnum.TRANSFER, OperatorRoleEnum.DISPATCHER,
            StringUtils.isBlank(cmd.reason()) ? "转派" : cmd.reason());
        notifySupport.toApplicant(order, "transferred", "您的预约已转派处理：" + order.getOrderNo());
        log.info("订单 {} 由 {} 转派至 {}，服务 {}", order.getId(), oldUserId, newUserId,
            profile.getServiceName());
    }

    /**
     * 管理员重开（全状态机唯一的逆向流转）。
     *
     * <p><b>20261007-chenweihua 修正</b>：重开不只是「把状态改回去」。取消与审批驳回
     * 都调过 {@code releaseSlots}，名额已经还给库存了；重开若不重新占位，
     * 这张单就变成「有单没位」——同一时段可以被卖两次，而两边都持有合法单据，
     * 事后无法判定谁该让位。这是审计中唯一可能造成<b>数据不一致</b>的遗留项。
     *
     * <p>处理方式：需要重新占位的场景先占位、占不到就整体回滚并给出可操作提示。
     * 占位与重开在同一个事务里，不存在「占了位但重开失败」或「重开了但没占位」的中间态。
     *
     * @param id     订单主键
     * @param reason 重开原因，必填
     */
    @Transactional(rollbackFor = Exception.class)
    public void reopen(Long id, String reason) {
        FeRsvOrder order = requireOrder(id);
        OrderStatusEnum before = transitionSupport.parseStatus(order.getStatus());
        // 用 load 而不是 requireProfile：服务已下线不该阻断管理员重开一张历史单，
        // 凭证类型取不到时只是不重签凭证，不影响订单本身能不能被救回来
        ServiceBookingProfile profile = serviceConfigGateway.load(order.getServiceId());
        transitionSupport.reopen(order, reason);
        if (needsReoccupy(before)) {
            reoccupySlots(order, reason);
            if (profile != null) {
                credentialGateway.reissue(order.getId(), profile.getCredentialType(), "重开后重签凭证");
            }
        }
        recordChange(order, "reopen", null, null, null, null, reason);
        notifySupport.toApplicant(order, "reopened", "您的预约已被重新开启：" + order.getOrderNo());
    }

    /**
     * 判断重开是否需要重新占位。
     * 20261007-chenweihua：只有「取消」与「审批驳回」两条路径调过 {@code releaseSlots}，
     * 也只有它们需要把名额拿回来。爽约 / 过期 / 过号不改库存（名额仍算在这张单上），
     * 对它们再占一次会变成重复占用——从超卖修成超占，只是换了个方向出错。
     */
    private boolean needsReoccupy(OrderStatusEnum before) {
        return before == OrderStatusEnum.CANCELLED || before == OrderStatusEnum.REJECTED;
    }

    /** 重新占用该单的时段名额；占不到即抛错，由外层事务整体回滚 */
    private void reoccupySlots(FeRsvOrder order, String reason) {
        List<Long> slotIds = resolveOccupiedSlotIds(order);
        if (slotIds.isEmpty()) {
            return;
        }
        try {
            slotInventoryGateway.reserve(order.getId(),
                toReservations(slotIds, order.getQuantity() == null ? 1 : order.getQuantity()));
        } catch (RuntimeException e) {
            // 把库存层的「时段已满」翻译成管理员能照着做的话：他要做的是改约或换时段，
            // 而不是去排查系统。原始异常仍留在日志里供定位
            log.warn("重开占位失败 orderId={} 时段 {} 原因={}", order.getId(), slotIds, e.getMessage());
            throw new ServiceException("重开失败：原时段已无可用名额，请先改约到其他时段再重开");
        }
        log.info("重开重新占位 orderId={} 时段 {} 原因={}", order.getId(), slotIds, reason);
    }

    /**
     * 工作台待办分页。
     * 20261007-chenweihua：与台账共用查询与装配，只在数据范围上不同（工作台看本部门及下级），
     * 这样「同一张单在台账与工作台显示的状态」永远一致。
     *
     * <p>20261007-chenweihua（审计修复）：受约人四 Tab 原先与派单员三 Tab 共用本方法，
     * 既不限「与谁相关」，也不被前端识别（后端只认三个 case）→ 任何登录用户打开受约人工作台，
     * 四个 Tab 拿到的都是全量订单，属于越权。这里按 Tab 语义分流：
     * 受约人四 Tab 强制限定 relatedUserId 为当前登录人。
     *
     * @param tab      Tab：派单员 pending_accept / pending_dispatch / sla_warn；
     *                 受约人 pending_confirm / pending_service / serving / finished
     * @param keyword  单号或申请人模糊匹配
     * @param bizForm  业务形态，可空
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return 分页结果
     */
    public PageResultVO<OrderVO> workbenchPending(String tab, String keyword, String bizForm,
                                                  Integer pageNum, Integer pageSize) {
        String resolvedTab = StringUtils.isNotBlank(tab) ? tab : "pending_accept";
        int page = pageNum == null ? 1 : pageNum;
        int size = pageSize == null ? 20 : pageSize;
        String trimmedKeyword = StringUtils.isNotBlank(keyword) ? keyword.trim() : null;
        // 受约人四 Tab 语义是「我现在该做什么」，只能看到与自己相关的单。
        // 派单员三 Tab 靠数据权限（部门及下级）划范围，不在此处限定个人。
        if (PROVIDER_TABS.contains(resolvedTab)) {
            Long currentUserId = currentUserId();
            if (currentUserId == null) {
                // 取不到登录人时返回空而不是放行：relatedUserId 为 null 会让 page()
                // 回落到 resolveForAdminList()（部门甚至全量口径），
                // 那正是本次要修的越权——宁可空列表，也不能凭「拿不到身份」就给人看全部单。
                log.warn("受约人工作台取不到当前登录人，返回空列表 tab={}", resolvedTab);
                return PageResultVO.empty(page, size);
            }
            PageResultVO<OrderVO> result = page(OrderPageQuery.builder()
                .bizForm(bizForm).orderNo(trimmedKeyword).applicantName(trimmedKeyword)
                .workbenchTab(resolvedTab).relatedUserId(currentUserId).build(), page, size);
            // 20261009-audit 补齐：受约人接单/拒单走 provider/{taskId}/handle，
            // 入口是待办主键。列表行补 taskId（按订单+受约人+待确认任务取），
            // 否则 provider 页按钮有动作却凑不出入参。
            if (result != null && result.getRows() != null && !result.getRows().isEmpty()) {
                for (OrderVO vo : result.getRows()) {
                    FeRsvOrderTask task = dispatchRepository.selectPendingTask(
                        Long.valueOf(vo.getId()), currentUserId, DISPATCH_TASK_TYPE);
                    if (task != null) {
                        vo.setTaskId(String.valueOf(task.getId()));
                    }
                }
            }
            return result;
        }
        // 20261009-audit 补齐：催办 POST /workbench/{taskId}/urge 的入口是待办主键，
        // 派单员三 Tab 同样需要 taskId，否则前端有催办按钮却凑不出入参。
        // 派单员视角不做 assignee 过滤，取该单当前最早到期的一条 pending 任务即可。
        PageResultVO<OrderVO> result = page(OrderPageQuery.builder()
            .bizForm(bizForm).orderNo(trimmedKeyword).applicantName(trimmedKeyword)
            .workbenchTab(resolvedTab).build(), page, size);
        if (result != null && result.getRows() != null && !result.getRows().isEmpty()) {
            for (OrderVO vo : result.getRows()) {
                List<FeRsvOrderTask> tasks = dispatchRepository.listTaskByOrder(
                    Long.valueOf(vo.getId()), List.of(TASK_STATUS_PENDING));
                if (!tasks.isEmpty()) {
                    vo.setTaskId(String.valueOf(tasks.get(0).getId()));
                }
            }
        }
        return result;
    }

    // ================================================================== 受约人待办

    /**
     * 受约人处理待办（接单 / 拒单 / 转派）。
     * 20261007-chenweihua：受约人端以「待办」为入口而不是以「订单」为入口，
     * 因为一个受约人同时手上有若干单，他关心的是「现在该我做什么」。
     *
     * @param taskId   待办主键
     * @param action   accept 接单 / reject 拒单 / transfer 转派
     * @param opinion  意见或拒单原因
     * @param toUserId 转派目标，action=transfer 时必填
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleTask(Long taskId, String action, String opinion, Long toUserId) {
        FeRsvOrderTask task = dispatchRepository.selectTaskById(taskId);
        if (task == null) {
            // 待办可能是被并发处理掉后前端仍停留在旧页面，给出明确提示而不是空指针
            throw new ServiceException("该待办不存在或已被处理，请刷新后重试");
        }
        FeRsvOrder order = requireOrder(task.getOrderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        switch (StringUtils.isBlank(action) ? "" : action) {
            case "accept" -> {
                OrderConfirmCmd confirm = new OrderConfirmCmd(order.getId(), "provider", true,
                    opinion, null, null);
                confirmProvider(order, profile, confirm, true);
            }
            case "reject" -> {
                OrderConfirmCmd confirm = new OrderConfirmCmd(order.getId(), "provider", false,
                    opinion, null, null);
                confirmProvider(order, profile, confirm, false);
            }
            case "transfer" -> transfer(new DispatchTransferCmd(order.getId(), toUserId, null, opinion));
            default -> throw new ServiceException("未知的处理动作：" + action);
        }
        task.setStatus("done").setHandleTime(transitionSupport.now())
            .setHandleResult(action).setOpinion(opinion);
        dispatchRepository.updateTask(task);
    }

    // ================================================================== 内部：流转分支

    /** 受约人确认：可同时改期改人（host_can_modify 控制） */
    private void confirmProvider(FeRsvOrder order, ServiceBookingProfile profile, OrderConfirmCmd cmd,
                                 boolean accepted) {
        if (!accepted) {
            transitionSupport.transit(order, OrderStateMachine.Action.PROVIDER_REJECT,
                profile.getFlowConfig(), OrderActionEnum.PROVIDER_REJECT, OperatorRoleEnum.PROVIDER,
                StringUtils.isBlank(cmd.opinion()) ? "受约人拒单" : cmd.opinion());
            // 拒单不判死：退回待派单由派单员重派，拒单原因写进派单记录备查
            FeRsvOrderDispatch pending = dispatchRepository.selectPendingDispatch(order.getId());
            if (pending != null) {
                pending.setAcceptStatus("rejected")
                    .setRejectReason(cmd.opinion())
                    .setAcceptTime(transitionSupport.now());
                dispatchRepository.updateDispatch(pending);
            }
            notifySupport.toApplicant(order, "provider_rejected", "受约人暂时无法承接该预约，正在为您重新安排");
            return;
        }
        if (cmd.newStartTime() != null || cmd.newResourceId() != null) {
            if (!profile.isHostCanModify()) {
                throw new ServiceException("该服务的受约人不允许改时间或改人，请先与申请人沟通后再确认");
            }
            applyHostModifyWithInventory(order, profile, cmd);
        }
        writeConfirm(order, "provider", "accept", cmd.opinion());
        transitionSupport.transit(order, OrderStateMachine.Action.PROVIDER_CONFIRM,
            profile.getFlowConfig(), OrderActionEnum.PROVIDER_CONFIRM, OperatorRoleEnum.PROVIDER,
            cmd.opinion());
        FeRsvOrderDispatch pending = dispatchRepository.selectPendingDispatch(order.getId());
        if (pending != null) {
            pending.setAcceptStatus("accepted").setAcceptTime(transitionSupport.now());
            dispatchRepository.updateDispatch(pending);
        }
        notifySupport.toApplicant(order, "provider_confirmed", "受约人已确认您的预约：" + order.getOrderNo());
    }

    /** 申请人确认：确认即预约成立，此时才签发凭证 */
    private void confirmApplicant(FeRsvOrder order, ServiceBookingProfile profile,
                                  OrderConfirmCmd cmd, boolean accepted) {
        if (!accepted) {
            // 申请人不接受受约人给的安排，等价于取消这一单
            OrderCancelCmd cancel = new OrderCancelCmd(order.getId(), "reject_confirm",
                StringUtils.isBlank(cmd.opinion()) ? "申请人未接受安排" : cmd.opinion());
            cancel(cancel);
            return;
        }
        writeConfirm(order, "applicant", "accept", cmd.opinion());
        OrderStatusEnum landed = transitionSupport.transit(order, OrderStateMachine.Action.APPLICANT_CONFIRM,
            profile.getFlowConfig(), OrderActionEnum.APPLICANT_CONFIRM, OperatorRoleEnum.APPLICANT,
            cmd.opinion());
        issueCredentialIfNeeded(order, profile, landed);
        notifySupport.toApplicant(order, "confirmed", "预约已确认：" + order.getOrderNo());
    }

    /** 结果确认：驳回触发返工，必须有原因 */
    private void confirmResult(FeRsvOrder order, ServiceBookingProfile profile,
                               OrderConfirmCmd cmd, boolean accepted) {
        if (!accepted && StringUtils.isBlank(cmd.opinion())) {
            throw new ServiceException("驳回服务结果时必须说明原因");
        }
        writeConfirm(order, "result", accepted ? "accept" : "reject", cmd.opinion());
        if (accepted) {
            OrderStatusEnum landed = transitionSupport.transit(order, OrderStateMachine.Action.CONFIRM_RESULT,
                profile.getFlowConfig(), OrderActionEnum.CONFIRM_RESULT, OperatorRoleEnum.APPLICANT,
                cmd.opinion());
            // 结果确认后若评价环节也关掉，就直接归档
            if (landed == OrderStatusEnum.COMPLETED) {
                notifySupport.toApplicant(order, "completed", "您的服务已完成：" + order.getOrderNo());
            } else {
                notifySupport.toApplicant(order, "result_confirmed", "服务结果已确认，请对本次服务作出评价");
            }
        } else {
            // 驳回不推进状态，只是把结果标记为驳回并要求受约人重录
            transitionSupport.trace(order, OrderActionEnum.CONFIRM_RESULT, OperatorRoleEnum.APPLICANT,
                "结果驳回：" + cmd.opinion());
            notifySupport.toApplicant(order, "result_rejected", "服务结果被驳回，请重新提交：" + order.getOrderNo());
        }
    }

    // ================================================================== 内部：组装

    /** 按需缴费 / 需审批决定下单落点，再交给状态机短路推进 */
    private OrderStatusEnum transitOnSubmit(FeRsvOrder order, ServiceBookingProfile profile) {
        OrderStatusEnum target;
        if (profile.isNeedApproval()) {
            // 需审批时停在待受理等审批：审批是受理前的闸口，不能让它被短路跳过
            order.setApprovalStatus("pending");
            orderRepository.update(order);
            target = OrderStatusEnum.SUBMITTED;
        } else if (profile.isNeedPay()) {
            target = stateMachine.submitTarget(true);
        } else {
            // 无需缴费时用动作求落点，让九项开关的短路逻辑继续生效
            target = stateMachine.targetOf(OrderStatusEnum.DRAFT, OrderStateMachine.Action.SUBMIT,
                profile.getFlowConfig());
        }
        if (target == null) {
            throw new ServiceException("该服务的流程配置异常，无法提交，请联系管理员");
        }
        OrderStatusEnum landed = transitionSupport.transitTo(order, target, OrderActionEnum.SUBMIT,
            OperatorRoleEnum.APPLICANT, "提交预约申请");
        issueCredentialIfNeeded(order, profile, landed);
        return landed;
    }

    /** 预约成立即签发凭证（服务配置了自动签发时） */
    private void issueCredentialIfNeeded(FeRsvOrder order, ServiceBookingProfile profile,
                                        OrderStatusEnum landed) {
        if (landed.getStepNo() >= OrderStatusEnum.CONFIRMED.getStepNo()
            && profile.isAutoIssueCredential()) {
            credentialGateway.issue(order.getId(), profile.getCredentialType());
        }
    }

    /**
     * 落库带单号撞车重试：多实例部署或应用重启后，本地序列重置可能撞
     * order_no 唯一索引；用当日已单量做种子重生成一次再插，仍失败则如实上抛。
     */
    private void insertOrderWithRetry(FeRsvOrder order, String prefix) {
        try {
            orderRepository.insert(order);
        } catch (DuplicateKeyException e) {
            LocalDateTime dayStart = order.getCreateTime() == null
                ? transitionSupport.now().toLocalDate().atStartOfDay()
                : order.getCreateTime().toLocalDate().atStartOfDay();
            order.setOrderNo(orderNoGenerator.next(prefix, orderRepository.maxSeqCreatedSince(dayStart)));
            orderRepository.insert(order);
        }
    }

    /**
     * 校验用户指定的受约资源在该时间窗内可约。
     *
     * <p>只在<b>显式指定</b>时校验：resourceIds 为空表示交由派单决定，
     * 那条路径已经在装候选时用同一端口过滤过一遍，重复校验只是多打一次查询。
     *
     * <p>时间窗缺失时跳过而不是报错：号源类预约下单时只有时段没有明确的起止时刻，
     * 此时无法判断排休，强行校验会把本来能下的单拦死。
     *
     * <p>多个资源里只要有一个不可约就整单拒绝：只拒绝那一个会建出「以为全约上了、
     * 实际少一个人」的单，而用户此刻看到的提示是下单成功。
     */
    private void validateResourcesAvailable(List<Long> resourceIds, LocalDateTime startTime,
                                            LocalDateTime endTime) {
        if (resourceIds.isEmpty() || startTime == null || endTime == null) {
            return;
        }
        for (Long resourceId : resourceIds) {
            if (resourceId == null) {
                continue;
            }
            if (!resourceQueryGateway.isAvailable(resourceId, startTime, endTime)) {
                throw new ServiceException("指定的受约人在该时段不可约（排休或已停用），请改选其他受约人或时间");
            }
        }
    }

    private FeRsvOrder buildOrder(OrderSubmitCmd cmd, ServiceBookingProfile profile, int quantity,
                                  List<Long> slotIds, List<Long> resourceIds) {
        LocalDateTime now = transitionSupport.now();
        BizFormEnum bizForm = profile.getBizForm() == null ? BizFormEnum.BOOKING : profile.getBizForm();
        FeRsvOrder order = new FeRsvOrder()
            // 20261007-chenweihua：首插就带当日种子（含软删行，仓储已保证），不能写死 0——
            // 应用重启后本地序列归零，写死 0 会生成 RSV...000001 与当日已有单撞唯一索引；
            // 且 PG 事务撞键即中止，insertOrderWithRetry 的补查种子在 PG 上拿不到（25P02）。
            .setOrderNo(orderNoGenerator.next(profile.getOrderNoPrefix(),
                orderRepository.maxSeqCreatedSince(now.toLocalDate().atStartOfDay())))
            .setServiceId(cmd.serviceId())
            .setSceneId(cmd.sceneId() == null ? profile.getSceneId() : cmd.sceneId())
            .setBizForm(bizForm.getCode())
            .setPortalId(profile.getPortalId())
            .setExternalApplicantId(cmd.externalApplicantId())
            .setServiceNameSnapshot(profile.getServiceName())
            .setServiceType(profile.getServiceType())
            .setApplicantUserId(currentUserId())
            .setApplicantName(resolveApplicantName(cmd))
            .setApplicantDeptId(currentDeptId())
            .setApplicantPhone(cmd.applicantPhone())
            .setApplicantType(cmd.externalApplicantId() != null
                ? ApplicantTypeEnum.EXTERNAL.getCode() : ApplicantTypeEnum.EMPLOYEE.getCode())
            .setResourceId(resourceIds.isEmpty() ? null : resourceIds.get(0))
            .setSlotId(slotIds.isEmpty() ? cmd.slotId() : slotIds.get(0))
            .setSlotDate(cmd.startTime() == null ? null : cmd.startTime().toLocalDate())
            .setStartTime(cmd.startTime())
            .setEndTime(cmd.endTime())
            .setQuantity(quantity)
            .setStatus(OrderStatusEnum.DRAFT.getCode())
            .setCurrentStep(OrderStatusEnum.DRAFT.getStepNo())
            .setPriority(DEFAULT_PRIORITY)
            .setApplyData(cmd.applyData())
            .setDispatchMode(profile.getDispatchMode())
            .setPayStatus(profile.isNeedPay() ? "unpaid" : "none")
            .setPayAmount(profile.getPayAmount())
            .setSource(StringUtils.isBlank(cmd.source()) ? "portal" : cmd.source())
            .setVersion(0)
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(now);
        applySlaIfNeeded(order, profile, now);
        applyFormSnapshot(order);
        return order;
    }

    /**
     * 落库表单定义快照（判据 6「快照隔离」）：apply_data 只存用户填写的值，
     * 表单结构（form-create rules）若按 serviceId 现查，后台改模板会让历史单展示跟着变。
     * 定义读取失败不阻断下单，仅留警告——此时 detail 端会回退到现查逻辑。
     */
    private void applyFormSnapshot(FeRsvOrder order) {
        try {
            FeRsvFormDef def = formDefRepository.selectByServiceAndType(order.getServiceId(), "apply");
            if (def != null) {
                order.setApplyFormId(def.getId());
                order.setApplyFormVersion(def.getVersion());
                order.setApplyFormContent(def.getFormContent());
            }
        } catch (Exception e) {
            log.warn("表单定义快照读取失败 serviceId={} 原因={}", order.getServiceId(), e.getMessage());
        }
    }

    /**
     * 按 SLA 双时钟算截止时间。
     * 20261007-chenweihua：本期只在服务配置带 SLA 时按固定分钟数推算，
     * 不实现「仅工作时间」的日历扣减——那需要节假日与作息表，属于配置域后续增强。
     * 先落一个可用的截止时间，比留空导致工作台的 sla_warn 永远为空要好。
     */
    private void applySlaIfNeeded(FeRsvOrder order, ServiceBookingProfile profile, LocalDateTime now) {
        if (!profile.isNeedApproval() && !"workorder".equals(order.getBizForm())
            && !"repair".equals(order.getBizForm())) {
            return;
        }
        order.setSlaFirstResponseDue(now.plusMinutes(profile.getLeadTimeMin() <= 0
            ? 30 : profile.getLeadTimeMin())).setSlaWarned("0");
    }

    private List<FeRsvOrderSlot> buildSlotRows(FeRsvOrder order, OrderSubmitCmd cmd, List<Long> slotIds,
                                              int quantity) {
        List<FeRsvOrderSlot> rows = new ArrayList<>();
        for (Long slotId : slotIds) {
            rows.add(new FeRsvOrderSlot()
                .setOrderId(order.getId())
                .setSlotId(slotId)
                .setResourceId(order.getResourceId())
                .setSlotDate(order.getSlotDate())
                .setStartTime(order.getStartTime())
                .setEndTime(order.getEndTime())
                .setQuantity(quantity));
        }
        if (rows.isEmpty() && cmd.startTime() != null) {
            // 号源类预约可能不落在具体时段行上（按日期计总量），此时仍记一条占用便于改约释放
            rows.add(new FeRsvOrderSlot()
                .setOrderId(order.getId())
                .setSlotId(cmd.slotId())
                .setResourceId(order.getResourceId())
                .setSlotDate(order.getSlotDate())
                .setStartTime(order.getStartTime())
                .setEndTime(order.getEndTime())
                .setQuantity(quantity));
        }
        return rows;
    }

    private List<FeRsvOrderSlot> buildSlotRowsFromOrder(FeRsvOrder order) {
        List<FeRsvOrderSlot> rows = new ArrayList<>();
        if (order.getSlotId() == null) {
            return rows;
        }
        rows.add(new FeRsvOrderSlot()
            .setOrderId(order.getId())
            .setSlotId(order.getSlotId())
            .setResourceId(order.getResourceId())
            .setSlotDate(order.getSlotDate())
            .setStartTime(order.getStartTime())
            .setEndTime(order.getEndTime())
            .setQuantity(order.getQuantity() == null ? 1 : order.getQuantity()));
        return rows;
    }

    private List<FeRsvOrderResource> buildResourceRows(FeRsvOrder order, List<Long> resourceIds) {
        List<FeRsvOrderResource> rows = new ArrayList<>();
        for (int i = 0; i < resourceIds.size(); i++) {
            rows.add(new FeRsvOrderResource()
                .setOrderId(order.getId())
                .setResourceId(resourceIds.get(i))
                .setResourceRole(i == 0 ? "main" : "assistant")
                .setStatus("pending"));
        }
        return rows;
    }

    private List<SlotReservation> toReservations(List<Long> slotIds, int quantity) {
        List<SlotReservation> reservations = new ArrayList<>();
        for (Long slotId : slotIds) {
            if (slotId != null) {
                reservations.add(new SlotReservation(slotId, quantity));
            }
        }
        return reservations;
    }

    private List<Long> resolveSlotIds(OrderSubmitCmd cmd) {
        List<Long> slotIds = new ArrayList<>();
        if (cmd.slotIds() != null) {
            for (Long slotId : cmd.slotIds()) {
                if (slotId != null) {
                    slotIds.add(slotId);
                }
            }
        }
        if (slotIds.isEmpty() && cmd.slotId() != null) {
            slotIds.add(cmd.slotId());
        }
        return slotIds;
    }

    private void applyReschedule(FeRsvOrder order, OrderRescheduleCmd cmd, ServiceBookingProfile profile) {
        if (cmd.newStartTime() != null) {
            order.setStartTime(cmd.newStartTime())
                .setSlotDate(cmd.newStartTime().toLocalDate());
        }
        if (cmd.newEndTime() != null) {
            order.setEndTime(cmd.newEndTime());
        }
        if (cmd.newSlotId() != null) {
            order.setSlotId(cmd.newSlotId());
        }
        if (cmd.newResourceId() != null) {
            order.setResourceId(cmd.newResourceId());
        }
        if (order.getSlotId() == null && cmd.newStartTime() != null) {
            log.info("改约未指定新时段，订单 {} 仅调整时间，库存不重占", order.getId());
        }
    }

    /**
     * 受约人确认时的改期改人：改字段之外，还必须把库存与凭证跟过来。
     *
     * <p>20261009-audit：原先这里只调 {@code applyHostModify} 改字段就流转，
     * 而语义完全相同的 {@code reschedule}（释放旧时段 → 重建明细 → 占新时段 → 重签凭证）
     * 与 {@code reopen}（占位 → 重签凭证）都做了这两步。缺掉的后果不是数据不好看，
     * 而是两处可被利用的不一致：
     * <ul>
     *   <li><b>超卖</b>：时段已经挪到新时间，库存还压在旧时段上，旧时段可以被再卖一次；</li>
     *   <li><b>旧凭证仍可用</b>：凭证上记的还是改前的时间与受约人，旧二维码照样核销通过。</li>
     * </ul>
     *
     * <p><b>为什么只改人不重占库存</b>：受约人换人但时间没动时，占用的是同一批时段，
     * 名额不该凭空多扣一次。这里以「时间是否变化」为界，与 reschedule 的
     * {@code timeChanged} 判定保持一致。
     *
     * <p>释放必须先于占用：反过来会在「新时段已满」时把旧时段也占着不放，
     * 受约人既改不成也退不掉。占不到位时由本方法所在事务整体回滚。
     */
    private void applyHostModifyWithInventory(FeRsvOrder order, ServiceBookingProfile profile,
                OrderConfirmCmd cmd) {
        boolean timeChanged = cmd.newStartTime() != null;
        if (timeChanged) {
            releaseSlots(order, "受约人改期释放旧时段");
        }
        applyHostModify(order, cmd);
        orderRepository.update(order);
        if (timeChanged) {
            orderRepository.deleteSlots(order.getId());
            orderRepository.insertSlots(buildSlotRowsFromOrder(order));
            slotInventoryGateway.reserve(order.getId(),
                toReservations(order.getSlotId() == null ? List.of() : List.of(order.getSlotId()),
                    order.getQuantity() == null ? 1 : order.getQuantity()));
        }
        // 改期改人都要重签：凭证上记的是受理时的时段与受约人，不重签等于旧码一直有效
        credentialGateway.reissue(order.getId(), profile.getCredentialType(), "受约人改期改人后重签凭证");
    }

    private void applyHostModify(FeRsvOrder order, OrderConfirmCmd cmd) {
        LocalDateTime oldStart = order.getStartTime();
        Long oldResource = order.getResourceId();
        if (cmd.newStartTime() != null) {
            order.setStartTime(cmd.newStartTime()).setSlotDate(cmd.newStartTime().toLocalDate());
        }
        if (cmd.newResourceId() != null) {
            order.setResourceId(cmd.newResourceId());
        }
        recordChange(order, "host_modify", oldStart, order.getEndTime(), order.getStartTime(),
            order.getEndTime(), "受约人确认时调整");
        if (oldResource != null && !oldResource.equals(order.getResourceId())) {
            recordProviderChange(order, oldResource, order.getResourceId());
        }
    }

    // ================================================================== 内部：记录与通知

    private void writeConfirm(FeRsvOrder order, String confirmType, String result, String opinion) {
        dispatchRepository.insertConfirm(new FeRsvOrderConfirm()
            .setOrderId(order.getId())
            .setConfirmType(confirmType)
            .setConfirmResult(result)
            .setOperatorId(currentUserId())
            .setOpinion(opinion)
            .setConfirmTime(transitionSupport.now()));
    }

    private void recordChange(FeRsvOrder order, String changeType, LocalDateTime oldStart,
                              LocalDateTime oldEnd, LocalDateTime newStart, LocalDateTime newEnd,
                              String reason) {
        traceRepository.insertChange(new FeRsvOrderChange()
            .setOrderId(order.getId())
            .setChangeType(changeType)
            .setOldStartTime(oldStart)
            .setOldEndTime(oldEnd)
            .setNewStartTime(newStart)
            .setNewEndTime(newEnd)
            .setReason(reason)
            .setOperatorId(currentUserId()));
    }

    private void recordProviderChange(FeRsvOrder order, Long oldProvider, Long newProvider) {
        traceRepository.insertChange(new FeRsvOrderChange()
            .setOrderId(order.getId())
            .setChangeType("provider_change")
            .setOldProviderId(oldProvider)
            .setNewProviderId(newProvider)
            .setReason("受约人变更")
            .setOperatorId(currentUserId()));
    }

    /**
     * 释放该单占用的时段库存。
     * 20261007-chenweihua：原先还传了一个 {@code profile} 参数但方法体从未使用它——
     * 一个不用的参数会让读者以为「释放行为跟服务配置有关」而去配置里找开关，
     * 实际上释放是无条件的。去掉。
     */
    private void releaseSlots(FeRsvOrder order, String scene) {
        List<Long> slotIds = resolveOccupiedSlotIds(order);
        if (slotIds.isEmpty()) {
            return;
        }
        slotInventoryGateway.release(order.getId(),
            toReservations(slotIds, order.getQuantity() == null ? 1 : order.getQuantity()));
        log.info("{} orderId={} 释放时段 {}", scene, order.getId(), slotIds);
    }

    /**
     * 解析该单实际占用的时段 ID。
     * 20261007-chenweihua：同时取「主时段 slot_id」与「明细表 fe_rsv_order_slot 里的多时段」，
     * 因为一次预约可以跨多个时段，只释放主时段会把其余时段的名额永久锁死。
     * 释放与重新占位共用本方法，避免两处各写一份而漏掉某一路来源。
     */
    private List<Long> resolveOccupiedSlotIds(FeRsvOrder order) {
        List<Long> slotIds = new ArrayList<>();
        if (order.getSlotId() != null) {
            slotIds.add(order.getSlotId());
        }
        for (FeRsvOrderSlot slot : orderRepository.listSlots(order.getId())) {
            if (slot.getSlotId() != null && !slotIds.contains(slot.getSlotId())) {
                slotIds.add(slot.getSlotId());
            }
        }
        return slotIds;
    }

    /**
     * 递补首位候补。
     * 20261007-chenweihua：取消或驳回释放出名额后立刻通知候补，而不是等定时任务扫——
     * 用户刚取消就有人被通知上，名额的周转速度直接决定候补功能是否有意义。
     * 通知失败不影响取消本身（候补是附加收益，不是取消的前置条件）。
     *
     * <p><b>20261007-chenweihua 修正</b>：原实现复用 {@code notifyQuietly(order, ...)}，
     * 而该方法一律发往 {@code order.getApplicantPhone()}——那是<b>刚取消的那个人</b>。
     * 结果是「谁取消谁收到『你候补的时段空出来了』」，真正的候补人一条都收不到，
     * 名额照旧空着直到过期。改为直接发往候补人（waiting.user_id）。
     */
    private void promoteWaiting(FeRsvOrder order, ServiceBookingProfile profile) {
        if (!profile.isWaitlistEnabled() || order.getSlotId() == null) {
            return;
        }
        List<FeRsvWaiting> queue = waitingRepository.listWaitingBySlot(order.getSlotId());
        for (FeRsvWaiting waiting : queue) {
            LocalDateTime expire = transitionSupport.now()
                .plusMinutes(profile.getWaitlistConfirmMin());
            int rows = waitingRepository.offer(waiting.getId(), "waiting", expire);
            if (rows == 0) {
                // 条件更新为 0 说明这条已被别的取消动作通知过，跳过即可，
                // 否则同一个人会被通知两次
                continue;
            }
            // 收件人必须是候补人本人，不是订单申请人；候补人没有手机号快照可依赖，
            // 用 userId 作为接收标识，由通知实现按用户 ID 解析实际通道
            notifySupport.toUser(waiting.getUserId(), order.getId(), "waitlist_offered",
                "您候补的时段已空出名额，请在 " + profile.getWaitlistConfirmMin() + " 分钟内确认");
            log.info("候补递补通知 waitingId={} userId={} slot={}", waiting.getId(),
                waiting.getUserId(), order.getSlotId());
            break;
        }
    }

    private void afterOrderCreated(FeRsvOrder order, ServiceBookingProfile profile,
                                   OrderStatusEnum landed, String reason) {
        notifySupport.toApplicant(order, "submitted", "您的预约已提交：" + order.getOrderNo());
        log.debug("下单完成 orderNo={} 落点={} 原因={}", order.getOrderNo(), landed.getCode(), reason);
    }

    // ================================================================== 内部：工具

    private ServiceBookingProfile requireProfile(Long serviceId) {
        ServiceBookingProfile profile = serviceConfigGateway.load(serviceId);
        if (profile == null) {
            throw new ServiceException("服务不存在或已下线，无法继续操作");
        }
        return profile;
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

    /**
     * 详情行级可见性校验（BOLA 防护）：列表走 dataScope 过滤，按 ID 直读的详情
     * 必须复用同一套服务端解析的范围，申请人本人/受约人本人可见，或落在可见部门内。
     */
    private void assertVisible(FeRsvOrder order) {
        Long me = currentUserId();
        if (me != null && (me.equals(order.getApplicantUserId())
            || me.equals(order.getAssigneeUserId()))) {
            return;
        }
        DataScopeFilter filter = dataScopeResolver.resolveForAdminList();
        if (LoginHelper.isSuperAdmin() || filter.isAll()) {
            return;
        }
        List<Long> deptIds = filter.getDeptIds();
        if (deptIds != null && deptIds.contains(order.getApplicantDeptId())) {
            return;
        }
        throw new ServiceException("无权查看该预约单");
    }

    private String inferConfirmType(OrderStatusEnum status) {
        return switch (status) {
            case ASSIGNED -> "provider";
            case PROVIDER_CONFIRMED -> "applicant";
            case FINISHED -> "result";
            default -> null;
        };
    }

    private String resolveApplicantName(OrderSubmitCmd cmd) {
        if (StringUtils.isNotBlank(cmd.applicantName())) {
            return cmd.applicantName();
        }
        return transitionSupport.currentUserName();
    }

    private String joinReason(String type, String reason) {
        if (StringUtils.isBlank(type)) {
            return StringUtils.isBlank(reason) ? "用户取消" : reason;
        }
        return StringUtils.isBlank(reason) ? type : type + "：" + reason;
    }

    private boolean isApplicant(FeRsvOrder order) {
        Long userId = currentUserId();
        return userId != null && userId.equals(order.getApplicantUserId());
    }

    private long todayCount(Long userId) {
        LocalDate today = LocalDate.now();
        return orderRepository.countByApplicant(userId, null, today.atStartOfDay(),
            today.plusDays(1).atStartOfDay(), QUOTA_STATUSES);
    }

    private long weekCount(Long userId) {
        LocalDate today = LocalDate.now();
        LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1L);
        return orderRepository.countByApplicant(userId, null, monday.atStartOfDay(),
            monday.plusWeeks(1).atStartOfDay(), QUOTA_STATUSES);
    }

    private long pendingCount(Long userId) {
        return orderRepository.countByApplicant(userId, null, null, null, IN_FLIGHT_STATUSES);
    }

    /**
     * 展开周期日期。
     * 20261007-chenweihua：上限 60 期——一次生成上百个订单既拖慢请求，
     * 也几乎一定是用户把「每周一次」误选成了「每天一次」；拦下来让他改对，比生成后逐个取消好。
     */
    /**
     * 建周期父单。
     *
     * <p>父单刻意<b>不占库存、不建时段明细、不参与流转</b>：它只是分组容器。
     * 让它走一遍子单的流程会凭空吃掉一份号源，而这份额度并不对应任何真实服务。
     *
     * <p>落在 draft 而不是别的中间态：仓储的列表查询已经按
     * 「id 出现在别人的 parent_order_id 里」把父单排除掉，
     * 用 draft 能让它在任何按状态统计的口径里都不被算作有效单。
     */
    private Long createRecurringParent(RecurringSubmitCmd cmd, ServiceBookingProfile profile,
                                       Long userId, int quantity) {
        LocalDateTime now = transitionSupport.now();
        BizFormEnum bizForm = profile.getBizForm() == null ? BizFormEnum.BOOKING : profile.getBizForm();
        FeRsvOrder parent = new FeRsvOrder()
            .setOrderNo(orderNoGenerator.next(profile.getOrderNoPrefix(),
                orderRepository.maxSeqCreatedSince(now.toLocalDate().atStartOfDay())))
            .setServiceId(cmd.serviceId())
            .setSceneId(profile.getSceneId())
            .setBizForm(bizForm.getCode())
            .setPortalId(profile.getPortalId())
            .setApplicantUserId(userId)
            .setApplicantDeptId(currentDeptId())
            .setApplicantType(ApplicantTypeEnum.EMPLOYEE.getCode())
            .setSlotDate(cmd.startDate())
            .setQuantity(quantity)
            .setStatus(OrderStatusEnum.DRAFT.getCode())
            .setCurrentStep(OrderStatusEnum.DRAFT.getStepNo())
            .setSource("portal")
            .setVersion(0)
            .setDelFlag("0")
            .setCreateBy(userId)
            .setCreateTime(now)
            .setUpdateTime(now);
        insertOrderWithRetry(parent, profile.getOrderNoPrefix());
        return parent.getId();
    }

    /**
     * 把子单挂到父单下。
     *
     * <p>只更新 parent_order_id 一个字段：子单其余字段刚由 submit 写好，
     * 这里用最小实体走 updateById，其余 null 字段会被跳过，不会把子单覆盖成半成品。
     */
    private void linkChildToParent(String childId, Long parentOrderId) {
        if (childId == null || parentOrderId == null) {
            return;
        }
        orderRepository.update(new FeRsvOrder()
            .setId(Long.valueOf(childId))
            .setParentOrderId(parentOrderId));
    }

    private List<LocalDate> expandRecurringDates(RecurringSubmitCmd cmd) {
        int limit = cmd.repeatCount() == null || cmd.repeatCount() <= 0
            ? 60 : Math.min(cmd.repeatCount(), 60);
        LocalDate cursor = cmd.startDate();
        List<LocalDate> dates = new ArrayList<>();
        String freq = StringUtils.isBlank(cmd.freq()) ? "weekly" : cmd.freq();
        for (int i = 0; i < limit; i++) {
            if (cmd.endDate() != null && cursor.isAfter(cmd.endDate())) {
                break;
            }
            if (matches(cursor, freq, cmd.weekDays(), cmd.monthDays())) {
                dates.add(cursor);
            }
            cursor = cursor.plusDays(1);
            // 按日推进而不是按月加，是为了让「每周一三五」这类跨周规则不需要额外的日历计算；
            // 代价是范围上限需要按天兜住（见下方 366 天上限）
            if (java.time.temporal.ChronoUnit.DAYS.between(cmd.startDate(), cursor) > 366) {
                break;
            }
        }
        return dates;
    }

    private boolean matches(LocalDate date, String freq, List<Integer> weekDays,
                            List<Integer> monthDays) {
        return switch (freq) {
            case "daily" -> true;
            case "monthly" -> monthDays == null || monthDays.isEmpty()
                || monthDays.contains(date.getDayOfMonth());
            default -> weekDays == null || weekDays.isEmpty()
                || weekDays.contains(date.getDayOfWeek().getValue());
        };
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }
}
