package org.flowengine.reservation.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.DispatchCandidateVO;
import org.flowengine.reservation.api.vo.DispatchResultVO;
import org.flowengine.reservation.api.vo.GrabPoolItemVO;
import org.flowengine.reservation.application.cmd.DispatchCmd;
import org.flowengine.reservation.application.cmd.GrabClaimCmd;
import org.flowengine.reservation.application.support.OrderNotifySupport;
import org.flowengine.reservation.application.support.OrderTransitionSupport;
import org.flowengine.reservation.application.support.ProviderNameSupport;
import org.flowengine.reservation.domain.entity.FeRsvGrabPool;
import org.flowengine.reservation.domain.entity.FeRsvOrder;
import org.flowengine.reservation.domain.entity.FeRsvOrderDispatch;
import org.flowengine.reservation.domain.entity.FeRsvOrderTask;
import org.flowengine.reservation.domain.enums.GrabPoolStatusEnum;
import org.flowengine.reservation.domain.enums.OperatorRoleEnum;
import org.flowengine.reservation.domain.enums.OrderActionEnum;
import org.flowengine.reservation.domain.enums.OrderStatusEnum;
import org.flowengine.reservation.domain.exception.ReservationDomainException;
import org.flowengine.reservation.domain.gateway.ResourceQueryGateway;
import org.flowengine.reservation.domain.gateway.ServiceConfigGateway;
import org.flowengine.reservation.domain.repository.FeRsvOrderDispatchRepository;
import org.flowengine.reservation.domain.repository.FeRsvOrderRepository;
import org.flowengine.reservation.domain.service.DispatchEngine;
import org.flowengine.reservation.domain.service.OrderStateMachine;
import org.flowengine.reservation.domain.valueobject.DispatchRuleProfile;
import org.flowengine.reservation.domain.valueobject.ResourceCandidate;
import org.flowengine.reservation.domain.valueobject.ServiceBookingProfile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 派单应用服务（P3-7）。
 * 20261007-chenweihua：承载「人工派单 / 自动派单 / 转派落库 / 抢单池」四条路径。
 *
 * <p><b>三条路径最后都收敛到 {@link #assign}</b>：人工点派、自动算出人、抢单抢到人，
 * 对订单产生的事实完全相同（换了受约人、进 ASSIGNED、生成待办）。
 * 若各写一遍，迟早出现「自动派单没生成待办」这种只在某一条路径上的缺失，
 * 而受约人端看不到待办就等于这单没人处理。
 *
 * <p><b>自动派单不抛异常</b>：无人可派是规则链里明确定义的分支（进抢单池或转人工），
 * 不是错误。抛异常会把「配置域资源查询端口未就绪」升级成「下单不可用」，
 * 让配置域的进度问题变成运行域故障。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchApplicationService {

    /** 在途状态：受约人手上还没结束的单 */
    private static final List<String> IN_FLIGHT_STATUSES = List.of("accepted", "assigned",
        "provider_confirmed", "confirmed", "pending_service_form", "ready", "servicing");
    /** 派单方式：顺延（本轮无人可派，留待下一轮） */
    private static final String DISPATCH_MODE_DEFERRED = "deferred";
    /** 派单状态：待派 */
    private static final String DISPATCH_STATUS_PENDING = "pending";

    private final FeRsvOrderRepository orderRepository;
    private final FeRsvOrderDispatchRepository dispatchRepository;
    private final ServiceConfigGateway serviceConfigGateway;
    private final ResourceQueryGateway resourceQueryGateway;
    private final OrderNotifySupport notifySupport;
    private final ProviderNameSupport providerNameSupport;
    private final DispatchEngine dispatchEngine;
    private final OrderStateMachine stateMachine;
    private final OrderTransitionSupport transitionSupport;

    /**
     * 人工派单。
     *
     * @param cmd 派单入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void manual(DispatchCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        Long targetUserId = cmd.toUserId();
        if (targetUserId == null && cmd.resourceId() == null) {
            throw new ServiceException("请选择派单给谁");
        }
        DispatchRuleProfile rule = serviceConfigGateway.loadDispatchRule(order.getServiceId());
        assign(order, profile, rule, cmd.resourceId(), targetUserId, "manual", null,
            StringUtils.isBlank(cmd.reason()) ? "人工派单" : cmd.reason(),
            providerNameSupport.resolve(order.getServiceId(), cmd.resourceId(), targetUserId));
    }

    /**
     * 自动派单。
     *
     * @param orderId 订单主键
     * @return 派单结果（已派出 / 已进抢单池 / 需人工）
     */
    @Transactional(rollbackFor = Exception.class)
    public DispatchResultVO auto(Long orderId) {
        FeRsvOrder order = requireOrder(orderId);
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        DispatchRuleProfile rule = serviceConfigGateway.loadDispatchRule(order.getServiceId());
        List<ResourceCandidate> candidates = loadCandidates(order.getServiceId(), order.getStartTime(),
            order.getEndTime());
        Optional<ResourceCandidate> picked = dispatchEngine.pick(rule, candidates,
            rule.getCursorValue());

        DispatchResultVO vo = new DispatchResultVO();
        if (picked.isPresent()) {
            ResourceCandidate candidate = picked.get();
            assign(order, profile, rule, candidate.getResourceId(), candidate.getUserId(), "auto",
                rule.getStrategy(), candidate.getMatchReason(), candidate.getResourceName());
            vo.setOutcome("dispatched")
                .setProviderUserId(str(candidate.getUserId()))
                .setProviderUserName(candidate.getResourceName())
                .setStrategy(rule.getStrategy())
                .setMatchReason(candidate.getMatchReason());
            return vo;
        }
        // P3-9 顺延：defer_times 此前只在装配时被读出来，从无代码消费，
        // 导致「热门资源 10 点全满、10:05 就有人空出来」这类可自救的单被直接抛给人工。
        // 次数没用完就留一条顺延流水、把单留在待派状态等下一轮；
        // 用尽后才进抢单池或转人工。
        int alreadyDeferred = countDeferred(order.getId());
        if (rule.getDeferTimes() > 0 && alreadyDeferred < rule.getDeferTimes()) {
            recordDefer(order, rule, alreadyDeferred + 1);
            vo.setOutcome("deferred")
                .setStrategy(rule.getStrategy())
                .setMatchReason("本轮无可派受约人，已顺延（第 " + (alreadyDeferred + 1) + "/"
                    + rule.getDeferTimes() + " 次）");
            log.info("自动派单顺延 orderId={} 第 {}/{} 次", order.getId(),
                alreadyDeferred + 1, rule.getDeferTimes());
            return vo;
        }
        // 无人可派：按规则链兜底。进池与转人工对用户是两件事，必须区分回传，
        // 否则前端只能显示「派单失败」，而运营需要知道「接下来该做什么」
        if (rule.isClaimPoolEnabled()) {
            FeRsvGrabPool pool = enterPool(order, rule);
            vo.setOutcome("to_pool").setStrategy(rule.getStrategy())
                .setMatchReason("候选不足，已进入抢单池")
                .setGrabDeadline(pool.getGrabDeadline());
        } else {
            vo.setOutcome("to_manual").setStrategy(rule.getStrategy())
                .setMatchReason("无可派受约人，需人工派单");
        }
        log.info("自动派单未命中 orderId={} 兜底={}", order.getId(), vo.getOutcome());
        return vo;
    }

    /**
     * 列出派单候选（工作台派单弹窗用）。
     *
     * @param orderId 订单主键
     * @return 候选列表，按在途量升序
     */
    public List<DispatchCandidateVO> candidates(Long orderId) {
        FeRsvOrder order = requireOrder(orderId);
        List<ResourceCandidate> candidates = loadCandidates(order.getServiceId(), order.getStartTime(),
            order.getEndTime());
        List<DispatchCandidateVO> rows = new ArrayList<>(candidates.size());
        for (ResourceCandidate candidate : candidates) {
            DispatchCandidateVO vo = new DispatchCandidateVO();
            vo.setUserId(str(candidate.getUserId()));
            vo.setResourceId(str(candidate.getResourceId()));
            vo.setUserName(candidate.getResourceName());
            vo.setLoadToday(candidate.getInFlightCount());
            vo.setScore(candidate.getScore());
            vo.setDistanceKm(candidate.getDistanceKm() < 0 ? null : candidate.getDistanceKm());
            vo.setMatchReason(candidate.getMatchReason() == null
                ? "在途 " + candidate.getInFlightCount() + " 单" : candidate.getMatchReason());
            vo.setTags(candidate.getTags());
            rows.add(vo);
        }
        return rows;
    }

    /**
     * 抢单。
     *
     * @param cmd 抢单入参
     */
    @Transactional(rollbackFor = Exception.class)
    public void grabClaim(GrabClaimCmd cmd) {
        FeRsvOrder order = requireOrder(cmd.orderId());
        ServiceBookingProfile profile = requireProfile(order.getServiceId());
        FeRsvGrabPool pool = dispatchRepository.selectGrabPool(order.getId());
        if (pool == null) {
            throw new ServiceException("该单不在抢单池中");
        }
        if (!GrabPoolStatusEnum.IN_POOL.getCode().equals(pool.getStatus())) {
            throw ReservationDomainException.grabbedByOther();
        }
        if (pool.getGrabDeadline() != null && pool.getGrabDeadline().isBefore(transitionSupport.now())) {
            throw new ServiceException("该单已过抢单时限，无法再抢");
        }
        Long userId = currentUserId();
        int version = pool.getVersion() == null ? 0 : pool.getVersion();
        // 条件更新：状态 + 版本双谓词。影响行数 0 就是被别人抢先了，
        // 必须报明确提示而不是继续往下派——继续派会出现两个受约人同时认为自己接了这一单
        int rows = dispatchRepository.claimGrabPool(order.getId(), userId, version);
        if (rows == 0) {
            throw ReservationDomainException.grabbedByOther();
        }
        pool.setStatus(GrabPoolStatusEnum.CLAIMED.getCode()).setClaimedBy(userId)
            .setClaimedTime(transitionSupport.now());
        DispatchRuleProfile rule = serviceConfigGateway.loadDispatchRule(order.getServiceId());
        assign(order, profile, rule, order.getResourceId(), userId, "claim", "pool_claim", "抢单",
            providerNameSupport.resolve(order.getServiceId(), order.getResourceId(), userId));
    }

    /**
     * 抢单池列表。
     *
     * @param limit 条数上限
     * @return 在池中的条目
     */
    public List<GrabPoolItemVO> grabPool(Integer limit) {
        List<FeRsvGrabPool> pool = dispatchRepository.listInPool(
            transitionSupport.now().plusYears(1), limit == null ? 50 : limit);
        if (pool.isEmpty()) {
            return List.of();
        }
        // 20261007-chenweihua：批量取订单，避免逐条 selectById 的 N+1。
        // 池子里的 serviceId/bizForm 是快照，但单号、服务名、时段只在订单上，必须回查订单——
        // 那就一次查完再用 Map 索引，而不是在循环里查 N 次
        List<Long> orderIds = pool.stream().map(FeRsvGrabPool::getOrderId)
            .filter(java.util.Objects::nonNull).distinct().toList();
        Map<Long, FeRsvOrder> orderById = orderRepository.selectByIds(orderIds).stream()
            .collect(java.util.stream.Collectors.toMap(FeRsvOrder::getId, o -> o, (a, b) -> a));
        LocalDateTime now = transitionSupport.now();
        List<GrabPoolItemVO> rows = new ArrayList<>(pool.size());
        for (FeRsvGrabPool item : pool) {
            FeRsvOrder order = orderById.get(item.getOrderId());
            GrabPoolItemVO vo = new GrabPoolItemVO();
            vo.setOrderId(str(item.getOrderId()));
            if (order != null) {
                vo.setOrderNo(order.getOrderNo());
                vo.setServiceName(order.getServiceNameSnapshot());
                vo.setSlotTime(order.getStartTime());
            }
            vo.setGrabDeadline(item.getGrabDeadline());
            // 剩余秒数由后端算：前端时钟可能被用户改过，倒计时会显示成负数或几小时，
            // 而用户会据此判断「还来得及吗」
            vo.setRemainSec(item.getGrabDeadline() == null ? null
                : Math.max(Duration.between(now, item.getGrabDeadline()).getSeconds(), 0L));
            rows.add(vo);
        }
        return rows;
    }

    // ================================================================== 内部

    /**
     * 催办（P3-12）。
     * 20261007-chenweihua：催办是「只提醒、不流转」的动作——待办状态与订单状态都不变，
     * 只把 urge_count 加一并留一条轨迹。刻意不与「超时自动改派」合并成一个动作：
     * 「催了但对方还是没做」是运营需要看到的事实，合并后就只剩「最后被改派了」，
     * 中间的推动过程全部丢失。
     *
     * <p>收件人是<b>待办负责人</b>而不是订单申请人——催办催的是「该干活的人」，
     * 申请人已经交完他那一部分了。这一点与 {@code promoteWaiting} 的教训相同：
     * 「发给申请人」不能作为所有通知的默认落点。
     *
     * @param taskId 待办主键
     * @param reason 催办说明，可空
     */
    @Transactional(rollbackFor = Exception.class)
    public void urge(Long taskId, String reason) {
        FeRsvOrderTask task = dispatchRepository.selectTaskById(taskId);
        if (task == null) {
            throw new ServiceException("待办不存在或已被删除");
        }
        if (!"pending".equals(task.getStatus())) {
            throw new ServiceException("该待办已处理完毕，无需催办");
        }
        FeRsvOrder order = orderRepository.selectById(task.getOrderId());
        if (order == null) {
            throw new ServiceException("待办对应的预约单不存在");
        }
        int urged = (task.getUrgeCount() == null ? 0 : task.getUrgeCount()) + 1;
        task.setUrgeCount(urged).setUpdateBy(currentUserId());
        dispatchRepository.updateTask(task);

        transitionSupport.trace(order, OrderActionEnum.URGE, OperatorRoleEnum.DISPATCHER,
            StringUtils.isBlank(reason) ? "第 " + urged + " 次催办"
                : "第 " + urged + " 次催办：" + reason);
        notifySupport.toUser(task.getAssigneeId(), order.getId(), "urged",
            "您有一项预约待办待处理（第 " + urged + " 次催办）：" + order.getOrderNo());
        log.info("催办 taskId={} orderId={} 次数={}", taskId, order.getId(), urged);
    }

    /**
     * 派单落库（三条路径的唯一收口）。
     * 20261007-chenweihua：顺序是「先写派单记录 → 再改订单 → 最后流转」。
     * 反过来的话，流转成功而派单记录写失败时，订单已经显示「已派单」，
     * 但派单留痕表里没有这一条——事后追责时无法回答「谁派的、派给谁、为什么」。
     */
    private void assign(FeRsvOrder order, ServiceBookingProfile profile, DispatchRuleProfile rule,
                        Long resourceId, Long userId, String mode, String strategy, String reason,
                        String providerName) {
        Long seq = dispatchRepository.countDispatch(order.getId()) + 1;
        Long previousUserId = order.getAssigneeUserId();
        LocalDateTime now = transitionSupport.now();

        FeRsvOrderDispatch dispatch = new FeRsvOrderDispatch()
            .setOrderId(order.getId())
            .setSeq(seq.intValue())
            .setFromUserId(previousUserId)
            .setDispatchMode(mode)
            .setStrategy(strategy)
            .setToResourceId(resourceId == null ? order.getResourceId() : resourceId)
            .setToUserId(userId)
            .setHitTrace(buildHitTrace(mode, strategy, reason))
            .setReason(reason)
            .setDispatchTime(now)
            .setAcceptStatus("pending");
        dispatchRepository.insertDispatch(dispatch);

        order.setAssigneeUserId(userId)
            .setResourceId(resourceId == null ? order.getResourceId() : resourceId)
            // 20261007-chenweihua：这里存的是「姓名快照」。原实现写 String.valueOf(userId)，
            // 前端「受约人」一栏显示成数字 ID。解析不到姓名时留 null 而不是回落成 ID
            .setProviderNameSnapshot(providerName)
            .setDispatchSource(mode)
            .setDispatchStatus("dispatched");
        orderRepository.update(order);

        if (userId != null) {
            createProviderTask(order, userId, providerName, rule, now);
        }
        // 20261007-chenweihua：用状态机判定「这一步能不能走」，不再硬编码 "accepted"。
        // DISPATCH 只在 ACCEPTED 生效（targetOf 其余状态返回 null），硬编码等于把
        // 「谁在什么状态可派单」这条规则在状态机之外又定义了一遍，状态机调整后这里不会跟着变。
        // 已在 ASSIGNED 之后重复派单（转派后又被自动派一次）不应把状态拉回去，故先判定再流转
        OrderStatusEnum current = transitionSupport.parseStatus(order.getStatus());
        if (stateMachine.targetOf(current, OrderStateMachine.Action.DISPATCH,
            profile.getFlowConfig()) != null) {
            transitionSupport.transit(order, OrderStateMachine.Action.DISPATCH, profile.getFlowConfig(),
                OrderActionEnum.DISPATCH, OperatorRoleEnum.DISPATCHER, reason);
        }
        notifySupport.toApplicant(order, "dispatched", "您有新的预约待确认：" + order.getOrderNo());
        log.info("派单完成 orderId={} mode={} seq={} toUser={}", order.getId(), mode, seq, userId);
    }

    private void createProviderTask(FeRsvOrder order, Long userId, String providerName,
                                    DispatchRuleProfile rule, LocalDateTime now) {
        int timeoutMin = rule == null || rule.getTimeoutMin() <= 0 ? 30 : rule.getTimeoutMin();
        FeRsvOrderTask task = new FeRsvOrderTask()
            .setOrderId(order.getId())
            .setTaskType("confirm")
            .setAssigneeId(userId)
            .setAssigneeName(providerName)
            .setStatus("pending")
            .setDueTime(now.plusMinutes(timeoutMin))
            .setUrgeCount(0)
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(now);
        dispatchRepository.insertTask(task);
    }

    /**
     * 统计本单已顺延过几次。
     *
     * <p>以顺延流水为准而不是算派单总次数：一单还会因「受约人拒单」产生转派流水，
     * 把拒单算进顺延额度，会让被拒过的单更快失去顺延机会——
     * 而拒单恰恰说明这个单更需要重新找人。
     */
    private int countDeferred(Long orderId) {
        List<FeRsvOrderDispatch> rows = dispatchRepository.listDispatch(orderId);
        if (rows == null || rows.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (FeRsvOrderDispatch row : rows) {
            if (DISPATCH_MODE_DEFERRED.equals(row.getDispatchMode())) {
                count++;
            }
        }
        return count;
    }

    /**
     * 记一条顺延流水并保持订单待派。
     *
     * <p>必须留痕：下一轮派单要靠它数出「已经顺延几次」，
     * 否则每轮都以为是第一次，顺延额度形同虚设（等于无限顺延）。
     */
    private void recordDefer(FeRsvOrder order, DispatchRuleProfile rule, int seq) {
        LocalDateTime now = transitionSupport.now();
        dispatchRepository.insertDispatch(new FeRsvOrderDispatch()
            .setOrderId(order.getId())
            .setSeq(seq)
            .setDispatchMode(DISPATCH_MODE_DEFERRED)
            .setStrategy(rule.getStrategy())
            .setDispatchTime(now)
            .setReason("本轮无可派受约人，按规则顺延")
            .setAcceptStatus("pending"));
        order.setDispatchSource("auto").setDispatchStatus(DISPATCH_STATUS_PENDING);
        orderRepository.update(order);
    }

    private FeRsvGrabPool enterPool(FeRsvOrder order, DispatchRuleProfile rule) {
        LocalDateTime now = transitionSupport.now();
        int claimMinutes = rule.getClaimMinutes() <= 0 ? 5 : rule.getClaimMinutes();
        FeRsvGrabPool pool = new FeRsvGrabPool()
            .setOrderId(order.getId())
            .setServiceId(order.getServiceId())
            .setBizForm(order.getBizForm())
            .setEnterPoolTime(now)
            .setGrabDeadline(now.plusMinutes(claimMinutes))
            .setMaxPerPerson(rule.getClaimMaxPerPerson())
            .setStatus(GrabPoolStatusEnum.IN_POOL.getCode())
            .setVersion(0)
            .setDelFlag("0")
            .setCreateBy(currentUserId())
            .setCreateTime(now);
        dispatchRepository.insertGrabPool(pool);
        order.setDispatchSource("claim").setDispatchStatus("in_pool");
        orderRepository.update(order);
        return pool;
    }

    /**
     * 装配候选受约人。
     * 20261007-chenweihua：主数据（有哪些人、有什么标签）来自配置域，
     * 负载（各自手上有几单在途）必须由运行域自己算——让配置域反查订单表，
     * 会把两个域的依赖方向掉个个儿，配置域从此无法独立演进。
     */
    private List<ResourceCandidate> loadCandidates(Long serviceId, LocalDateTime startTime,
                                                   LocalDateTime endTime) {
        List<ResourceCandidate> base = resourceQueryGateway.listCandidates(serviceId);
        if (base == null || base.isEmpty()) {
            return List.of();
        }
        List<Long> userIds = new ArrayList<>(base.size());
        for (ResourceCandidate candidate : base) {
            if (candidate.getUserId() != null) {
                userIds.add(candidate.getUserId());
            }
        }
        Map<Long, Long> inFlight = orderRepository.countInFlightByUser(userIds, IN_FLIGHT_STATUSES);
        List<ResourceCandidate> result = new ArrayList<>(base.size());
        for (ResourceCandidate candidate : base) {
            // 排休判定是硬条件：派给正在休假的人，用户会等到服务当天才发现没人来
            if (!resourceQueryGateway.isAvailable(candidate.getResourceId(), startTime, endTime)) {
                log.debug("资源 {} 在 {} ~ {} 不可用（排休/停用），排除",
                    candidate.getResourceId(), startTime, endTime);
                continue;
            }
            Long load = inFlight.get(candidate.getUserId());
            result.add(ResourceCandidate.builder()
                .resourceId(candidate.getResourceId())
                .userId(candidate.getUserId())
                .resourceName(candidate.getResourceName())
                .deptId(candidate.getDeptId())
                .tags(candidate.getTags())
                .inFlightCount(load == null ? 0 : load.intValue())
                .score(candidate.getScore())
                .distanceKm(candidate.getDistanceKm())
                .build());
        }
        return result;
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

    private static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 组装 hit_trace 命中链路 JSON。
     * 20261009-audit：列类型为 jsonb，直接塞纯文本 reason 写入报
     * 「jsonb 但表达式为 character varying」——任何派单路径（manual/auto/claim）都会 500，
     * 任务表因此始终为 0 行，催办无对象。改为序列化为 JSON 对象，jsonb 可落，
     * 且工作台可解析「谁派的 / 什么策略 / 为什么」。
     */
    static String buildHitTrace(String mode, String strategy, String reason) {
        Map<String, String> trace = new LinkedHashMap<>();
        trace.put("mode", mode);
        if (StringUtils.isNotBlank(strategy)) {
            trace.put("strategy", strategy);
        }
        trace.put("reason", reason);
        try {
            return new ObjectMapper().writeValueAsString(trace);
        } catch (Exception e) {
            // JsonUtils.toJsonString 依赖 Spring 容器，纯函数/单测场景不可用，这里本地序列化。
            // 规范 §5.5：捕获后必须包装为 ServiceException 再抛。ServiceException 无 (String, Throwable)
            // 构造器，直接传 e 会命中 (String, Object...) 变长参数重载并被当成格式化占位符吃掉，
            // 因此这里显式 log.error 保留栈，异常本身只带可读文案。
            log.error("hit_trace 序列化失败，mode={}, strategy={}", mode, strategy, e);
            throw new ServiceException("派单轨迹序列化失败：" + e.getMessage());
        }
    }
}
