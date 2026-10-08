package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.entity.FeRsvServiceRule;
import org.flowengine.reservation.domain.entity.FeRsvSlot;
import org.flowengine.reservation.domain.entity.FeRsvSlotException;
import org.flowengine.reservation.domain.entity.FeRsvSlotRule;
import org.flowengine.reservation.domain.exception.ReservationDomainException;
import org.flowengine.reservation.domain.repository.FeRsvServiceRuleRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotExceptionRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotRepository;
import org.flowengine.reservation.domain.repository.FeRsvSlotRuleRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 时段库存应用服务（占用 / 释放 / 生成 / 查询）。
 * 20261007-chenweihua：本类是「预约系统最要命的问题」——超卖——的唯一防线。
 * 全系统只有这里能写 booked_count，且只经由 FeRsvSlotRepository 的条件更新方法。
 *
 * <p><b>为什么占用路径里一次查询都没有</b>：任何「先 select 出容量、在Java 里比较、
 * 再 updateById 写回」的写法，在两个请求同时进来时都会读到同一个旧容量，
 * 两边都认为「还剩 1 个」，最后卖出 2 个。这类超卖不抛异常、不打错误日志，
 * 用户侧表现是「两个人都预约成功，现场只有一把椅子」，
 * 等到现场才发现时已经无法回溯。所以占用只认数据库返回的影响行数。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SlotInventoryApplicationService {

    private final FeRsvSlotRepository slotRepository;
    private final FeRsvSlotRuleRepository slotRuleRepository;
    private final FeRsvSlotExceptionRepository slotExceptionRepository;
    private final FeRsvServiceRuleRepository serviceRuleRepository;
    private final ObjectMapper objectMapper;

    /** 提前生成天数缺省值：服务规则未配置时用它，与 DDL 的 DEFAULT 30 保持一致 */
    private static final int DEFAULT_GEN_AHEAD_DAYS = 30;
    /** 展开上限：一天展开出上万档通常意味着 time_from/time_to 配错（如 00:00-23:59 配 1 分钟档） */
    private static final int MAX_SLOTS_PER_DAY = 500;
    /** 批量写库分片大小：一次拼几千个 VALUES 会让 SQL 文本过大且锁住过多行 */
    private static final int INSERT_BATCH_SIZE = 200;

    // ===== P2-13 占用 =====

    /**
     * 占用时段库存（单个时段）。
     *
     * @param slotId 时段主键
     * @param count  占用份数
     * @throws ServiceException 抢位失败时抛出，消息是用户能看懂的话
     */
    @Transactional(rollbackFor = Exception.class)
    public void reserve(Long slotId, int count) {
        if (slotRepository.reserve(slotId, count) == 0) {
            // 走到这里只有三种可能：容量不够、时段被关闭、时段根本不存在。
            // 三者对用户是同一件事（这个时段约不了），故统一提示，
            // 区分只会让用户看到「时段不存在」这种让人困惑的措辞
            throw ReservationDomainException.slotFull();
        }
    }

    /**
     * 占用一组时段，整组全成功或全不成功。
     *
     * @param slotCounts 时段主键 → 份数；为空直接返回（没选时段不是错误）
     * @throws ServiceException 任一时段不可占时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public void reserveAll(Map<Long, Integer> slotCounts) {
        if (slotCounts == null || slotCounts.isEmpty()) {
            return;
        }
        // 各时段份数相同时（连号、多人同行是主路径）走一条批量语句；
        // 份数不同时逐条扣，保证语义仍是「按各自的份数」
        Set<Integer> distinctCounts = new LinkedHashSet<>(slotCounts.values());
        if (distinctCounts.size() == 1) {
            List<Long> slotIds = List.copyOf(slotCounts.keySet());
            if (slotRepository.reserveAll(slotIds, distinctCounts.iterator().next()) != slotIds.size()) {
                throw ReservationDomainException.slotFull();
            }
            return;
        }
        for (Map.Entry<Long, Integer> entry : slotCounts.entrySet()) {
            if (slotRepository.reserve(entry.getKey(), entry.getValue()) == 0) {
                // 整组回滚由本方法的事务保证：前面已成功的扣减会一并撤销，
                // 不需要调用方逐个补偿——补偿代码本身也可能失败，失败即脏库存
                throw ReservationDomainException.slotFull();
            }
        }
    }

    // ===== P2-14 释放 =====

    /**
     * 释放时段库存（取消 / 改约 / 驳回时调用）。
     *
     * <p>刻意<b>不</b>抛异常：释放是善后动作，此时抛出去会让整个取消流程失败，
     * 用户看到的是「取消失败」而名额也没回来，比少回几个名额更糟。
     * 释放失败只记日志，靠人工对账兜底。
     *
     * @param slotId 时段主键
     * @param count  释放份数
     */
    @Transactional(rollbackFor = Exception.class)
    public void release(Long slotId, int count) {
        if (slotRepository.release(slotId, count) == 0) {
            log.warn("释放时段库存未生效，可能已重复释放，slotId={} count={}", slotId, count);
        }
    }

    /**
     * 批量释放时段库存。
     *
     * @param slotCounts 时段主键 → 份数；为空直接返回
     */
    @Transactional(rollbackFor = Exception.class)
    public void releaseAll(Map<Long, Integer> slotCounts) {
        if (slotCounts == null || slotCounts.isEmpty()) {
            return;
        }
        int released = 0;
        for (Map.Entry<Long, Integer> entry : slotCounts.entrySet()) {
            released += slotRepository.release(entry.getKey(), entry.getValue());
        }
        if (released < slotCounts.size()) {
            log.warn("批量释放库存有 {} 个时段未生效（多为重复释放），请求 {} 个，实际 {} 个",
                    slotCounts.size() - released, slotCounts.size(), released);
        }
    }

    // ===== P2-15 时段生成 =====

    /**
     * 按时段规则展开生成库存时段。
     *
     * @param serviceId 服务主键
     * @param dateFrom  起始日期（含），为空则从今天起
     * @param dateTo    截止日期（含），为空则按服务规则的提前生成天数推算
     * @return 实际新生成的时段数
     */
    @Transactional(rollbackFor = Exception.class)
    public int generate(Long serviceId, LocalDate dateFrom, LocalDate dateTo) {
        if (serviceId == null) {
            return 0;
        }
        LocalDate start = dateFrom != null ? dateFrom : LocalDate.now();
        // 区间是闭区间，所以 plusDays(genAheadDays) 生成的是「今天 + 未来 genAheadDays 天」，
        // 共 genAheadDays + 1 天。这与「提前 N 天可约」的运营心智一致：
        // genAheadDays=30 时，用户今天能约到 30 天后那一天。
        // 若改成 minusDays(1) 让总数正好等于 N，会让最后一天约不到，
        // 而运营查「提前 30 天」时按自然语言理解不会想到差一天
        LocalDate end = dateTo != null ? dateTo : start.plusDays(resolveGenAheadDays(serviceId));
        if (end.isBefore(start)) {
            throw new ServiceException("生成截止日期不能早于起始日期");
        }
        // 先把整个区间的规则一次取回，而不是逐天查：
        // 逐天查会产生 (天数 × 规则数) 次数据库往返，30 天 5 条规则就是 150 次
        List<FeRsvSlotRule> rules = slotRuleRepository.listEnabledByServiceId(serviceId);
        if (rules.isEmpty()) {
            log.info("服务 {} 未配置时段规则，跳过生成", serviceId);
            return 0;
        }
        int generated = 0;
        for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
            generated += generateOneDate(serviceId, date, rules);
        }
        log.info("服务 {} 时段生成完成，区间[{}, {}]，新生成 {} 个", serviceId, start, end, generated);
        return generated;
    }

    /**
     * 按时段规则批量生成库存时段（前端只提交 slotRuleId/from/to）。
     *
     * <p>前端 slot 生成表单只持有规则与日期区间，不感知 serviceId；
     * 这里先按规则主键取回 serviceId 再委托 {@link #generate(Long, LocalDate, LocalDate)}，
     * 避免把「规则属于哪个服务」这层耦合推到前端。
     *
     * @param slotRuleId 时段规则主键
     * @param dateFrom   起始日期（含）
     * @param dateTo     截止日期（含）
     * @return 实际新生成的时段数
     */
    @Transactional(rollbackFor = Exception.class)
    public int generateByRule(Long slotRuleId, LocalDate dateFrom, LocalDate dateTo) {
        if (slotRuleId == null) {
            throw new ServiceException("时段规则主键不能为空");
        }
        FeRsvSlotRule rule = slotRuleRepository.selectById(slotRuleId);
        if (rule == null) {
            throw new ServiceException("时段规则不存在或已删除");
        }
        return generate(rule.getServiceId(), dateFrom, dateTo);
    }

    /**
     * 生成某一天的时段。
     * 单独拆出来是因为它必须是「一天内完整算完再落库」——
     * 边算边写会在中途抛异常时留下半天的时段，前台看到「今天有上午、没下午」的怪状态。
     */
    private int generateOneDate(Long serviceId, LocalDate date, List<FeRsvSlotRule> rules) {
        List<FeRsvSlot> candidates = expandSlots(serviceId, date, rules);
        if (candidates.isEmpty()) {
            return 0;
        }
        // 整日关闭的例外直接跳过：这时生成出来的时段必然全部不可约，
        // 生成它们只是浪费库存表空间，还让「已关闭」与「容量为0」两种状态混在一起
        List<FeRsvSlotException> exceptions = slotExceptionRepository.listByDate(serviceId, null, date);
        candidates = applyExceptions(candidates, exceptions);
        if (candidates.isEmpty()) {
            return 0;
        }
        return insertSkipDuplicate(candidates);
    }

    /**
     * 把规则展开成一天的具体时段。
     */
    private List<FeRsvSlot> expandSlots(Long serviceId, LocalDate date, List<FeRsvSlotRule> rules) {
        List<FeRsvSlot> slots = new ArrayList<>();
        // 同一 (resource, start, end) 只保留一条：多条规则可能展开出重叠时段，
        // 而唯一索引会把后写的撞掉并抛唯一冲突，不如在内存里去重来得安静
        Set<String> seen = new LinkedHashSet<>();
        for (FeRsvSlotRule rule : rules) {
            if (!isEffectiveOn(rule, date)) {
                continue;
            }
            for (TimeRange range : expandRanges(rule)) {
                if (slots.size() >= MAX_SLOTS_PER_DAY) {
                    log.warn("服务 {} 在 {} 展开时段超过上限 {}，剩余规则已跳过，请检查时段规则的时间范围与间隔",
                            serviceId, date, MAX_SLOTS_PER_DAY);
                    return slots;
                }
                FeRsvSlot slot = new FeRsvSlot()
                        .setCapacity(rule.getCapacity() == null ? 1 : rule.getCapacity())
                        .setBookedCount(0)
                        .setLockedCount(0)
                        .setWaitlistCount(0)
                        .setStatus("open")
                        .setVersion(0)
                        .setGenSource("rule")
                        .setServiceId(serviceId)
                        .setResourceId(rule.getResourceId())
                        .setSlotDate(date)
                        .setStartTime(range.start())
                        .setEndTime(range.end())
                        .setSessionName(rule.getRuleName());
                // 同一 (resource, 起, 止) 只保留一条：多条规则可能展开出重叠时段，
                // 而唯一索引会把后写的撞掉并抛唯一冲突，不如在内存里去重来得安静
                if (seen.add(slot.identityKey())) {
                    slots.add(slot);
                }
            }
        }
        return slots;
    }

    /**
     * 规则是否在这一天生效。
     */
    private static boolean isEffectiveOn(FeRsvSlotRule rule, LocalDate date) {
        if (rule.getDateFrom() != null && date.isBefore(rule.getDateFrom())) {
            return false;
        }
        return rule.getDateTo() == null || !date.isAfter(rule.getDateTo());
    }

    /**
     * 把一条规则展开成若干起止区间。
     *
     * <p>两条路径：配了固定场次就用sessions（运营手工排的场景，如「上午门诊 09:30 一档」），
     * 没配就按 time_from 到 time_to 以 interval_min 滚动切分。
     * 优先 sessions 是因为它表达力更强——滚动切分表达不出不等长的场次。
     */
    private List<TimeRange> expandRanges(FeRsvSlotRule rule) {
        List<TimeRange> fixed = parseFixedSessions(rule.getSessions());
        if (!fixed.isEmpty()) {
            return fixed;
        }
        LocalTime from = rule.getTimeFrom();
        LocalTime to = rule.getTimeTo();
        if (from == null || to == null || !to.isAfter(from)) {
            // 没有时间范围也没有固定场次，规则本身就没配完整。
            // 静默跳过而不是生成零时段：跳过后这一天的时段数量异常，运营从数据上能看出来问题
            log.warn("时段规则 {} 缺少 time_from/time_to 且无固定场次，已跳过", rule.getId());
            return List.of();
        }
        // 间隔缺省取时段长度：多数场景两者相等，与其给个魔法默认值让配置者困惑，
        // 不如用「不重叠连续铺满」这个最符合直觉的解释
        int step = rule.getIntervalMin() != null && rule.getIntervalMin() > 0
                ? rule.getIntervalMin()
                : (rule.getSlotMinutes() != null && rule.getSlotMinutes() > 0 ? rule.getSlotMinutes() : 30);
        List<TimeRange> ranges = new ArrayList<>();
        LocalTime cursor = from;
        // 循环上限与 expandSlots 的 MAX_SLOTS_PER_DAY 呼应，
        // 防止 time_to=23:59 配 interval=1 时算出五万档把内存吃光
        while (cursor.isBefore(to)) {
            LocalTime end = cursor.plusMinutes(step);
            // 末档不足整档时按实际结束时间收口，而不是硬撑到 step：
            // 撑到 step 会让该档越界到 time_to 之后，用户看到「17:30-18:00」却在下班后
            ranges.add(new TimeRange(cursor, end.isAfter(to) ? to : end));
            cursor = end;
            if (ranges.size() >= MAX_SLOTS_PER_DAY) {
                break;
            }
        }
        return ranges;
    }

    /**
     * 解析固定场次 JSON。
     *
     * <p>解析失败返回空列表而非抛异常：sessions 是 jsonb，运营可能手改成非法结构，
     * 一条坏数据不该让整天的时段生成全部失败。
     * 返回空会让该规则走滚动切分路径，退化但可用。
     */
    private List<TimeRange> parseFixedSessions(String sessions) {
        if (sessions == null || sessions.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = objectMapper.readTree(sessions);
            if (!root.isArray()) {
                return List.of();
            }
            List<TimeRange> ranges = new ArrayList<>();
            for (JsonNode node : root) {
                LocalTime start = parseTime(node, "start");
                LocalTime end = parseTime(node, "end");
                if (start != null && end != null && end.isAfter(start)) {
                    ranges.add(new TimeRange(start, end));
                }
            }
            return ranges;
        } catch (Exception e) {
            log.warn("固定场次 JSON 解析失败，将退回滚动切分，原始值={}", sessions, e);
            return List.of();
        }
    }

    private static LocalTime parseTime(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        try {
            // 同时兼容 "09:30" 与 570（秒）两种写法：运营从别处粘贴过来时两种都见过
            if (value.isNumber()) {
                return LocalTime.ofSecondOfDay(value.asInt());
            }
            return LocalTime.parse(value.asText());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 应用时段例外到候选时段上。
     *
     * @param candidates 当天展开出的时段
     * @param exceptions 当天的例外
     * @return 应用例外后的时段；整日关闭时返回空列表
     */
    private List<FeRsvSlot> applyExceptions(List<FeRsvSlot> candidates, List<FeRsvSlotException> exceptions) {
        if (exceptions == null || exceptions.isEmpty()) {
            return candidates;
        }
        List<FeRsvSlot> result = new ArrayList<>(candidates);
        for (FeRsvSlotException exception : exceptions) {
            if ("close".equals(exception.getExceptionType())) {
                return List.of();
            }
        }
        for (FeRsvSlotException exception : exceptions) {
            if ("capacity".equals(exception.getExceptionType()) && exception.getCapacity() != null) {
                // 容量调整要区分资源：服务级例外（有resourceId=null）适用于全部，
                // 资源级例外只改自己的那些时段，否则会把别的医生名额也改了
                for (FeRsvSlot slot : result) {
                    if (matchResource(slot, exception.getResourceId())) {
                        slot.setCapacity(exception.getCapacity());
                    }
                }
            }
        }
        // partial 例外最后统一做剔除
        List<FeRsvSlotException> partialClosed = exceptions.stream()
                .filter(e -> "partial".equals(e.getExceptionType()))
                .toList();
        if (partialClosed.isEmpty()) {
            return result;
        }
        List<FeRsvSlot> kept = new ArrayList<>();
        for (FeRsvSlot slot : result) {
            boolean inClosedRange = partialClosed.stream().anyMatch(e ->
                    matchResource(slot, e.getResourceId()) && covers(e, slot));
            if (!inClosedRange) {
                kept.add(slot);
            }
        }
        return kept;
    }

    /**
     * 例外的时间范围是否覆盖该时段。
     * 用<b>相交</b>而非「完全包含」：关闭 10:00-11:00 而时段是 09:30-10:30 时，
     * 该时段有一半在关闭范围内，必须整档剔除，否则用户会约到一个有一半已停诊的时段。
     */
    private static boolean covers(FeRsvSlotException exception, FeRsvSlot slot) {
        LocalTime from = exception.getTimeFrom();
        LocalTime to = exception.getTimeTo();
        if (from == null || to == null) {
            // 没填时间范围的 partial 例外按整日处理，与 close 同义
            return true;
        }
        return slot.getStartTime().isBefore(to) && slot.getEndTime().isAfter(from);
    }

    private static boolean matchResource(FeRsvSlot slot, Long exceptionResourceId) {
        return exceptionResourceId == null || exceptionResourceId.equals(slot.getResourceId());
    }

    /**
     * 落库并跳过已存在的时段。
     *
     * <p>「查已存在 → 过滤 → 批量插」这个顺序本身有窗口：两个生成任务并发时
     * 都会查到空集，然后都去插，同一批时段里后到的撞唯一索引。
     * 所以真正兜底的是唯一约束 + 捕获冲突——查已存在只是<b>减少</b>冲突的优化，
     * 不是正确性保证。把正确性寄托在它上面正是并发重复生成的真正成因。
     *
     * @return 实际插入的条数
     */
    private int insertSkipDuplicate(List<FeRsvSlot> slots) {
        // 20261007-chenweihua 审计修复：原实现拿第一条的 resourceId 查已存在集合，
        // 而候选里可含多个资源（多条规则各自 resourceId），其余资源的已有时段查不到，
        // 只能撞唯一约束兜底——insertBatch 整批一条语句时一个冲突会让该资源本批新时段全部丢失。
        // 按 resourceId 分组各自预过滤，返回计数才准确。
        Set<String> existingKeys = new java.util.HashSet<>();
        // 服务级时段 resourceId 可为 null，分组键走字符串避免 groupingBy 的 null key NPE
        Map<String, List<FeRsvSlot>> byResource = slots.stream()
                .collect(Collectors.groupingBy(s -> String.valueOf(s.getResourceId())));
        for (Map.Entry<String, List<FeRsvSlot>> group : byResource.entrySet()) {
            Long resourceId = "null".equals(group.getKey()) ? null : Long.valueOf(group.getKey());
            for (FeRsvSlot existing : slotRepository.listExisting(
                    slots.get(0).getServiceId(), resourceId, slots.get(0).getSlotDate())) {
                existingKeys.add(existing.identityKey());
            }
        }
        FeRsvSlot sample = slots.get(0);

        List<FeRsvSlot> toInsert = slots.stream()
                .filter(s -> !existingKeys.contains(s.identityKey()))
                .toList();
        int inserted = 0;
        for (int start = 0; start < toInsert.size(); start += INSERT_BATCH_SIZE) {
            List<FeRsvSlot> chunk = toInsert.subList(start, Math.min(start + INSERT_BATCH_SIZE, toInsert.size()));
            try {
                inserted += slotRepository.insertBatch(chunk);
            } catch (DuplicateKeyException e) {
                // 唯一冲突 = 另一个生成任务刚插过同一批，属正常并发而非异常。
                // 这里不能按「整批已存在」处理：冲突只发生在批次内首批撞车的那些行，
                // 直接 continue 会让后续分片全部丢失，表现为「部分日期的时段莫名其妙少了」
                log.debug("时段批量插入命中唯一冲突，本批部分已存在，size={}", chunk.size());
            }
        }
        return inserted;
    }

    /**
     * 解析提前生成天数。
     * 取服务规则而非服务主档：gen_ahead_days 定义在fe_rsv_service_rule 上，
     * 且支持资源级覆盖（同一个服务的不同资源可有不同的可预约窗口）。
     */
    private int resolveGenAheadDays(Long serviceId) {
        FeRsvServiceRule rule = serviceRuleRepository.resolveEffective(serviceId, null);
        if (rule != null && rule.getGenAheadDays() != null && rule.getGenAheadDays() > 0) {
            return rule.getGenAheadDays();
        }
        return DEFAULT_GEN_AHEAD_DAYS;
    }

    // ===== P2-16 查询 =====

    /**
     * 查时段库存，供前台时段选择器用。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，为空表示不限
     * @param dateFrom   起始日期（含）
     * @param dateTo     截止日期（含）
     * @return 时段列表，每项带 remain（Java 侧算出的剩余）
     */
    public List<SlotView> querySlots(Long serviceId, Long resourceId, LocalDate dateFrom, LocalDate dateTo) {
        List<FeRsvSlot> slots = slotRepository.listByServiceAndDate(serviceId, resourceId, dateFrom, dateTo);
        return slots.stream().map(SlotView::of).toList();
    }

    /**
     * 时段库存视图。
     * 20261007-chenweihua：单独建VO 而不是直接返回实体，
     * 是为了把 remain（派生值，只存在于响应里）与实体里的持久化列区分开——
     * 前端看到 remain 就知道它不是库里的数，不会误以为「改了库里的 remain 就能改余量」。
     */
    public record SlotView(Long id, Long serviceId, Long resourceId, LocalDate slotDate,
                           LocalTime startTime, LocalTime endTime, String sessionName,
                           int capacity, int bookedCount, int lockedCount, int remain,
                           String status, String genSource) {

        static SlotView of(FeRsvSlot slot) {
            return new SlotView(slot.getId(), slot.getServiceId(), slot.getResourceId(),
                    slot.getSlotDate(), slot.getStartTime(), slot.getEndTime(), slot.getSessionName(),
                    nvl(slot.getCapacity()), nvl(slot.getBookedCount()), nvl(slot.getLockedCount()),
                    slot.remain(), slot.getStatus(), slot.getGenSource());
        }

        private static int nvl(Integer value) {
            return value == null ? 0 : value;
        }
    }

    /**
     * 时段起止区间。
     */
    private record TimeRange(LocalTime start, LocalTime end) {
    }
}