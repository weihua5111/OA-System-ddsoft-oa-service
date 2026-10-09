package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvSlaPolicy;
import org.flowengine.reservation.domain.repository.FeRsvSlaPolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * SLA 策略应用服务。
 * 20261007-chenweihua：ITIL 双时钟（首次响应 + 解决）是本模块最贴近业务的一环，
 * 且两个截止时间必须独立判定——先响应不代表会解决，反过来也一样。
 *
 * <p><b>为什么把时限算成绝对时间点再比</b>：SLA 判定的输入里有「已过时长」和
 * 「是否工作时间」，两者都随时间变化。若每次判定都从创建时刻重算，
 * 中间挂起 3 天再解冻时会被算成已经超时，而实际按业务约定挂起期间不计时。
 * 落成绝对时间点后，挂起/解冻只需把顺延量计入余量，判定逻辑不必知道历史上发生过什么。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SlaPolicyApplicationService {

    private final FeRsvSlaPolicyRepository slaPolicyRepository;
    private final ObjectMapper objectMapper;

    /** 默认预警阈值百分比：未配置时用它，与 DDL 的 DEFAULT 80 保持一致 */
    private static final int DEFAULT_WARN_RATIO = 80;
    /** 时限合理性下限：小于 1 分钟的时限在实务里等于没有，时钟抖动就会误报 */
    private static final int MIN_LIMIT_MINUTES = 1;
    /** 工作日起始时刻（business_hour_only 口径） */
    private static final LocalTime WORK_START = LocalTime.of(9, 0);
    /** 工作日结束时刻 */
    private static final LocalTime WORK_END = LocalTime.of(18, 0);

    // ===== 判定 =====

    /**
     * 计算某工单应遵守的 SLA 承诺（两个截止时间点）。
     *
     * @param slaId   策略主键
     * @param startAt 计时起点（受理时间）
     * @param policy  已加载的策略；传 null 则按 slaId 现查
     * @return 截止时间，无可用策略返回 null
     */
    public SlaDeadline resolveDeadline(Long slaId, LocalDateTime startAt, FeRsvSlaPolicy policy) {
        FeRsvSlaPolicy effective = policy != null ? policy : slaPolicyRepository.selectById(slaId);
        if (effective == null) {
            return null;
        }
        if (!effective.hasAnyLimit()) {
            // 两个时钟都为 0 的策略不是「不考核」，而是配错了。
            // 当成不考核会让工单悄悄丢掉时限监控，直到投诉才发现没人管 SLA
            log.warn("SLA 策略两个时钟均为 0，视为未配置 slaId={} code={}", effective.getId(), effective.getCode());
            return null;
        }
        LocalDateTime base = startAt == null ? LocalDateTime.now() : startAt;
        int firstResponseMin = limit(effective.getFirstResponseMin());
        int resolveMin = limit(effective.getResolveMin());
        return new SlaDeadline(
                deadline(effective, base, firstResponseMin),
                deadline(effective, base, resolveMin),
                firstResponseMin,
                resolveMin,
                effective);
    }

    /**
     * 按服务与优先级解析生效策略并算截止时间。
     *
     * @param serviceId 服务 ID
     * @param priority  优先级
     * @param startAt   计时起点
     * @return 截止时间，无匹配策略返回 null
     */
    public SlaDeadline resolveByService(Long serviceId, String priority, LocalDateTime startAt) {
        FeRsvSlaPolicy policy = slaPolicyRepository.resolveEffective(serviceId, priority);
        return policy == null ? null : resolveDeadline(null, startAt, policy);
    }

    /**
     * 判定当前是否已超时 / 是否该预警。
     *
     * @param deadline       已算好的截止时间
     * @param now            当前时间
     * @param suspendMinutes 已挂起分钟数（累计），非挂起制 SLA 传 0
     * @return 判定结果；deadline 为 null 表示未纳入考核
     */
    public SlaStatus evaluate(SlaDeadline deadline, LocalDateTime now, long suspendMinutes) {
        if (deadline == null) {
            return SlaStatus.unmonitored(DEFAULT_WARN_RATIO);
        }
        LocalDateTime current = now == null ? LocalDateTime.now() : now;
        // 挂起期间不计时：把顺延量加到「剩余时间」上，等价于暂停时钟，
        // 但不需要改写已落库的绝对截止时间（那样历史记录就无法复盘了）
        long suspendSeconds = Math.max(0, suspendMinutes) * 60L;
        int warnRatio = normalizeRatio(deadline.policy() == null ? null : deadline.policy().getWarnRatio());
        return new SlaStatus(
                state(deadline.firstResponseDue(), deadline.firstResponseMin(), current, suspendSeconds),
                state(deadline.resolveDue(), deadline.resolveMin(), current, suspendSeconds),
                warnRatio);
    }

    /**
     * 单个时钟的余量判定。
     *
     * @param due            截止时间点
     * @param totalMinutes   该时钟的总时限分钟数，0 表示不考核
     * @param now            当前时间
     * @param suspendSeconds 累计挂起秒数
     */
    private ClockState state(LocalDateTime due, int totalMinutes, LocalDateTime now, long suspendSeconds) {
        if (due == null || totalMinutes < MIN_LIMIT_MINUTES) {
            return ClockState.na();
        }
        long remaining = Duration.between(now, due).getSeconds() + suspendSeconds;
        return new ClockState(remaining, totalMinutes * 60L, remaining < 0);
    }

    /**
     * 按时钟口径算截止时间点。
     *
     * <p>business_hour_only=1 时按工作日 09:00-18:00 顺延：非工作时段不消耗额度。
     * 这不是可有可无的细节——只按自然时间算的话，周五下午报的修，
     * 4 小时后就是周一上午超时，而资源周六不值班，等于凭空判了一次违约。
     */
    private LocalDateTime deadline(FeRsvSlaPolicy policy, LocalDateTime startAt, int limitMinutes) {
        if (limitMinutes < MIN_LIMIT_MINUTES) {
            return null;
        }
        if (!"1".equals(policy.getBusinessHourOnly())) {
            return startAt.plusMinutes(limitMinutes);
        }
        return addBusinessMinutes(startAt, limitMinutes);
    }

    /** 在工作时间口径下累加分钟数，周末与工作日 18:00 后不计入 */
    private LocalDateTime addBusinessMinutes(LocalDateTime start, int minutes) {
        LocalDateTime cursor = moveIntoBusinessTime(start);
        int remaining = minutes;
        while (remaining > 0) {
            long available = Duration.between(cursor, cursor.toLocalDate().atTime(WORK_END)).toMinutes();
            if (remaining <= available) {
                return cursor.plusMinutes(remaining);
            }
            remaining -= (int) available;
            cursor = nextWorkDayStart(cursor.toLocalDate());
        }
        return cursor;
    }

    /** 把起点挪到最近的工作时间内：周末顺延到周一 09:00，工作日早于 9 点提前到 9 点，18:00 后顺延到次日 */
    private LocalDateTime moveIntoBusinessTime(LocalDateTime time) {
        if (isWeekend(time)) {
            // 传当天而不是当天减一天：nextWorkDayStart 内部已含「+1 天」，
            // 这里再减一次会把周六错当成周五的下一个工作日
            return nextWorkDayStart(time.toLocalDate());
        }
        if (time.toLocalTime().isBefore(WORK_START)) {
            return time.toLocalDate().atTime(WORK_START);
        }
        if (!time.toLocalTime().isBefore(WORK_END)) {
            return nextWorkDayStart(time.toLocalDate());
        }
        return time;
    }

    /** 从给定日期的次日起找下一个工作日 09:00 */
    private LocalDateTime nextWorkDayStart(LocalDate date) {
        LocalDateTime cursor = date.plusDays(1).atTime(WORK_START);
        while (isWeekend(cursor)) {
            cursor = cursor.plusDays(1);
        }
        return cursor;
    }

    private boolean isWeekend(LocalDateTime time) {
        return time.getDayOfWeek().getValue() >= 6;
    }

    /**
     * 算出距预警阈值还剩多少分钟，供提醒任务批量扫描。
     *
     * @param policy  策略
     * @param minutes 时限分钟数
     * @param startAt 计时起点
     * @return 预警触发时间点；该时钟不监控返回 null
     */
    public LocalDateTime warnAt(FeRsvSlaPolicy policy, int minutes, LocalDateTime startAt) {
        if (policy == null || minutes < MIN_LIMIT_MINUTES) {
            return null;
        }
        int ratio = normalizeRatio(policy.getWarnRatio());
        // 已消耗时长 = 总时限 × 阈值%。比率与 shouldWarn 同口径：
        // 这里若写成 (100 - ratio)，两个方法对「阈值」的理解会相反，
        // 表现是定时提醒按 A 时刻发、行内角标按 B 时刻亮，两处对不上且谁也说不清
        int consumedMinutes = minutes * ratio / 100;
        LocalDateTime base = startAt == null ? LocalDateTime.now() : startAt;
        return "1".equals(policy.getBusinessHourOnly())
                ? addBusinessMinutes(base, consumedMinutes)
                : base.plusMinutes(consumedMinutes);
    }

    /**
     * 解析通知/升级对象列表（jsonb 数组，元素形如 {@code {"role":"supervisor","minutes":30}}）。
     *
     * @param policy      策略
     * @param notification true 取 warnTo（预警通知），false 取 escalateTo（逐级升级）
     * @return 配置步骤，空配置返回空列表
     */
    public List<EscalationStep> parseEscalations(FeRsvSlaPolicy policy, boolean notification) {
        String json = notification ? policy.getWarnTo() : policy.getEscalateTo();
        List<EscalationStep> steps = new ArrayList<>();
        if (json == null || json.isBlank()) {
            return steps;
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(json);
        } catch (Exception ex) {
            log.warn("SLA 通知/升级配置不是合法 JSON，按空处理 json={}", json);
            return steps;
        }
        if (!node.isArray()) {
            return steps;
        }
        for (JsonNode item : node) {
            String role = item.path("role").asText(null);
            boolean hasMinutes = item.hasNonNull("minutes") && item.get("minutes").canConvertToInt();
            if (role != null && !role.isBlank() && hasMinutes && item.get("minutes").asInt() >= 0) {
                steps.add(new EscalationStep(role.trim(), item.get("minutes").asInt()));
            }
        }
        return steps;
    }

    // ===== 管理 =====

    /** 分页查策略（分页参数在应用层夹逼到合法区间） */
    public PageResultVO<FeRsvSlaPolicy> page(Integer pageNum, Integer pageSize, Long serviceId,
                                             String status, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        PageResult<FeRsvSlaPolicy> result = slaPolicyRepository.selectPage(num, size, serviceId, status, keyword);
        return PageResultVO.of(result.getRows(), result.getTotal(), num, size);
    }

    /**
     * 保存策略。
     *
     * <p>校验编码唯一与「至少一个时钟有值」：允许两个时钟都为 0 存进去的话，
     * 运营在列表里看到的是「保存成功」，直到工单开始跑才发现这条策略不生效。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvSlaPolicy policy) {
        if (policy == null) {
            throw new ServiceException("策略不能为空");
        }
        if (policy.getCode() == null || policy.getCode().isBlank()) {
            throw new ServiceException("策略编码不能为空");
        }
        if (!policy.hasAnyLimit()) {
            throw new ServiceException("首次响应时限与解决时限至少要填一个");
        }
        if (slaPolicyRepository.existsByCode(policy.getCode(), policy.getId())) {
            throw new ServiceException("策略编码已存在：" + policy.getCode());
        }
        if (policy.getId() == null) {
            return slaPolicyRepository.insert(policy);
        }
        slaPolicyRepository.update(policy);
        return policy.getId();
    }

    /** 逻辑删除策略 */
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("策略主键不能为空");
        }
        slaPolicyRepository.deleteById(id);
    }

    /** 按主键查策略 */
    public FeRsvSlaPolicy detail(Long id) {
        return slaPolicyRepository.selectById(id);
    }

    private int limit(Integer value) {
        return value == null ? 0 : value;
    }

    /** 预警阈值夹到 (0, 100]：越界值退回默认 80，避免出现「阈值 0 = 一开始就预警」这种误解性配置 */
    private int normalizeRatio(Integer value) {
        return value == null || value <= 0 || value > 100 ? DEFAULT_WARN_RATIO : value;
    }

    /**
     * SLA 截止时间。
     *
     * @param firstResponseDue 首次响应截止
     * @param resolveDue       解决截止
     * @param firstResponseMin 首次响应时限分钟数，0 表示不考核
     * @param resolveMin       解决时限分钟数，0 表示不考核
     * @param policy           生效策略
     */
    public record SlaDeadline(LocalDateTime firstResponseDue, LocalDateTime resolveDue,
                              int firstResponseMin, int resolveMin, FeRsvSlaPolicy policy) {
    }

    /**
     * 单个时钟的余量。
     *
     * @param remainingSeconds 剩余秒数，负数表示已超时
     * @param totalSeconds     该时钟总时限秒数（不随时间变化，预警阈值要拿它当分母）
     * @param breached         是否已超时
     */
    public record ClockState(long remainingSeconds, long totalSeconds, boolean breached) {

        /** 该时钟是否纳入考核 */
        public boolean monitored() {
            return totalSeconds > 0;
        }

        /** 剩余分钟数，展示用 */
        public long remainingMinutes() {
            return remainingSeconds / 60;
        }

        static ClockState na() {
            return new ClockState(0, 0, false);
        }

        /**
    /**
     * 是否该发预警：剩余时间已不足总时限的 (100 - warn_ratio)%。
     *
     * <p><b>口径</b>：DDL 注释是「过了 warn_ratio% 时长就预警」，
     * 已过 80% 等价于只剩 20%，所以判据是 {@code remaining / total <= (100 - warn_ratio) / 100}。
     * 写成 {@code warn_ratio} 会让它在刚开始就触发——阈值完全失效，
     * 且这种错配不会抛异常，只表现为「预警一直亮着」，极难自查。
     *
     * <p>分母必须是总时限。拿剩余时间自己比自己，算出来恒为「已过 0%」，
     * 同样会让预警每轮都触发。用整数运算而非浮点，是避免在阈值边界上抖动。
     */
    public boolean shouldWarn(int warnRatio) {
        if (!monitored() || breached) {
            return false;
        }
        return remainingSeconds * 100 <= (long) totalSeconds * (100 - warnRatio);
    }
    }

    /**
     * 两个时钟的联合判定结果。
     *
     * @param firstResponse 首次响应余量
     * @param resolve       解决余量
     * @param warnRatio     预警阈值百分比
     */
    public record SlaStatus(ClockState firstResponse, ClockState resolve, int warnRatio) {

        /** 至少一个时钟已超时 */
        public boolean breached() {
            return firstResponse.breached() || resolve.breached();
        }

        /** 至少一个时钟该预警 */
        public boolean shouldWarn() {
            return firstResponse.shouldWarn(warnRatio) || resolve.shouldWarn(warnRatio);
        }

        /** 是否纳入考核；两个时钟都未配置时为 false，前端据此隐藏整块 SLA 区块 */
        public boolean monitored() {
            return firstResponse.monitored() || resolve.monitored();
        }

        static SlaStatus unmonitored(int warnRatio) {
            return new SlaStatus(ClockState.na(), ClockState.na(), warnRatio);
        }
    }

    /** 通知/升级的一级配置 */
    public record EscalationStep(String role, int minutes) {
    }
}
