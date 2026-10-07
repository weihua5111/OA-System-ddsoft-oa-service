package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.reservation.domain.entity.FeRsvRecurringTemplate;
import org.flowengine.reservation.domain.repository.FeRsvRecurringTemplateRepository;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 周期性预约模板应用服务。
 * 20261007-chenweihua：P2-25。与运行域 {@code submitRecurring} 的一次性展开互补——
 * 那条路径是用户当场提交就立刻建出全部子单，本服务是模板落库后由每日任务补齐。
 *
 * <p><b>两种模式各自适用的场景</b>：
 * 一次性展开适合「下周固定来三次保洁」，用户当场就要看到全部期次；
 * 模板适合「从下周起每周二上午来一次，直到我叫停」——用户改主意时只影响没生成的期次。
 *
 * <p><b>已生成期数靠配置精确算，不加计数字段</b>：命中哪些日期完全由
 * freq + weekDays/monthDays + startDate 决定，把「起始日到某日之间命中几次」直接算出来即可，
 * 落一个 generated_count 反而多一个要与配置保持同步的冗余状态——
 * 用户改weekDays 的那一刻它就会与事实脱节。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecurringTemplateApplicationService {

    private final FeRsvRecurringTemplateRepository templateRepository;
    private final ObjectMapper objectMapper;

    /** daily */
    private static final String FREQ_DAILY = "daily";
    /** weekly */
    private static final String FREQ_WEEKLY = "weekly";
    /** monthly */
    private static final String FREQ_MONTHLY = "monthly";

    /**
     * 展开时的天数硬上限。
     *
     * <p>不是安全冗余而是必需的：{@code from} 与 {@code to} 相隔数年时（模板配了 2030 年截止日
     * 而调用方误传 today..endDate），不设上限就会逐日推进几百万次；
     * 而 monthly 配了越界月日导致永不命中时，也会靠它兜住不死循环。
     */
    private static final int MAX_EXPAND_DAYS = 3660;

    /** 无上界时的替身日期，等价于「不限结束」 */
    private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

    /**
     * 每日补齐：把今天该生成的模板逐个推进。
     *
     * <p><b>顺序是「先抢协调权，再看要不要生成」</b>：先调条件更新推进 last_generate_date，
     * 拿到影响行数 1 才继续；0 说明别的实例已经抢到今天的补齐权，直接放弃。
     * 反过来做（先生成后推进）会出现两个实例各建一批的重复单，
     * 而且推进发生在生成之后，事务回滚会把 last_generate_date 一起退回去，下轮再来一遍。
     *
     * @param today 今天
     * @param limit 本轮最多处理模板数
     * @return 本轮命中补齐的模板数
     */
    public int runDailyFill(LocalDate today, int limit) {
        if (today == null) {
            return 0;
        }
        List<FeRsvRecurringTemplate> templates = templateRepository.listForDailyFill(today, limit);
        int generated = 0;
        for (FeRsvRecurringTemplate template : templates) {
            // 今天不是该生成的日期（周三跑的 weekly 模板只配了周一）时不消耗补齐权，
            // last_generate_date 保持不动，留给下一个真正命中的日期
            if (!matchesOn(template, today) || reachedEnd(template, today)) {
                continue;
            }
            if (templateRepository.advanceLastGenerateDate(template.getId(), today) == 0) {
                // 已被其他实例抢到今天的补齐权，放弃以免重复建单
                continue;
            }
            // 子单创建交由调用方接在这里；本服务只负责把「今天该不该生成」判准并占位，
            // 建单要经过时段库存扣减与防超卖，那是运行域的职责
            generated++;
            log.info("周期模板命中补齐：templateId={} freq={}", template.getId(), template.getFreq());
        }
        return generated;
    }

    /**
     * 展开指定区间内还允许生成的日期。
     *
     * <p><b>{@code repeatCount} 是「区间内结果条数上限」而不是「循环天数上限」</b>——
     * 运行域 {@code OrderApplicationService#expandRecurringDates} 把两者混为一谈，
     * 用 {@code for (i = 0; i < repeatCount; i++)} 按天推进，
     * 于是「每周一、重复 60 次」要循环 60 天才凑出 1 期，limit=60 最多只展开 8 期。
     * 本方法按「已生成期数」扣减后再封顶，语义与字段名一致。
     *
     * @param template 模板
     * @param from     起始日（含），为空取模板 startDate
     * @param to       截止日（含），为空取模板 endDate
     * @return 该生成的日期列表，按时间升序
     */
    public List<LocalDate> expand(FeRsvRecurringTemplate template, LocalDate from, LocalDate to) {
        List<LocalDate> result = new ArrayList<>();
        LocalDate startDate = startDateOf(template);
        if (startDate == null) {
            return result;
        }
        LocalDate cursor = from != null ? from : startDate;
        if (cursor.isBefore(startDate)) {
            // 模板没生效的日期不展开
            cursor = startDate;
        }
        // 未指定上界且模板也没给 endDate 时用 MAX 值代替 null，
        // 让下面的循环条件统一走「不晚于 end」而不用额外的 null 分支
        LocalDate end = to != null ? to : (realEndDateOf(template) == null ? MAX_DATE : realEndDateOf(template));
        // repeat_count 扣掉 from 之前已生成的期数，才是本次还能展开的条数
        int remaining = remainingCount(template, cursor);
        // 日期配置只取决于模板，与循环变量无关：循环外解析一次供每天复用。
        // 逐日调 matchesOn 会让同一段 jsonb 被 Jackson 解析 MAX_EXPAND_DAYS 遍
        Set<Integer> weekDays = weekDaysOf(template);
        Set<Integer> monthDays = monthDaysOf(template);
        for (int i = 0; i < MAX_EXPAND_DAYS && !cursor.isAfter(end); i++) {
            if (remaining == 0) {
                break;
            }
            if (matchByRule(template, cursor, weekDays, monthDays)) {
                result.add(cursor);
                remaining--;
            }
            cursor = cursor.plusDays(1);
        }
        // 撞到天数硬上限而退出时说明结果是残缺的：调用方（预览接口、建单流程）
        // 拿到这份列表会以为「后面没有了」，实际只是没扫到。
        // 不限次数又没配截止日的模板最容易撞上——区间一直延伸到 MAX_DATE。
        if (!cursor.isAfter(end) && remaining > 0) {
            log.warn("周期模板展开被天数上限截断，结果不完整 templateId={} freq={} 已生成={} 扫到={}",
                    template.getId(), template.getFreq(), result.size(), cursor);
        }
        return result;
    }

    /**
     * 查单个模板。
     *
     * @param id 模板主键
     * @return 模板实体；不存在或已删除返回 null
     */
    public FeRsvRecurringTemplate getById(Long id) {
        return templateRepository.selectById(id);
    }

    /**
     * 查某服务下的模板列表（含停用），供管理页展示。
     *
     * @param serviceId 服务主键，为空则查全部
     * @return 模板列表
     */
    public List<FeRsvRecurringTemplate> listByServiceId(Long serviceId) {
        return templateRepository.listByServiceId(serviceId);
    }

    /**
     * 判断某天是否命中模板的频次规则。
     *
     * <p>只管「这一天的星期/日期对不对」，不管次数与截止日——那两个由
     * {@link #reachedEnd} 与 {@link #countMatched} 负责。拆开是因为
     * 「该生成」与「还允许生成」是两个正交的问题：
     * weekly 模板在周三命中规则，但 repeatCount 可能已经用完。
     *
     * @param template 模板
     * @param date     待判定日期
     * @return 命中返回 true
     */
    public boolean matchesOn(FeRsvRecurringTemplate template, LocalDate date) {
        if (template == null || date == null) {
            return false;
        }
        LocalDate startDate = startDateOf(template);
        if (startDate == null || date.isBefore(startDate)) {
            return false;
        }
        String freq = template.getFreq();
        if (FREQ_WEEKLY.equals(freq)) {
            return weekDaysOf(template).contains(date.getDayOfWeek().getValue());
        }
        if (FREQ_MONTHLY.equals(freq)) {
            return matchesMonthly(monthDaysOf(template), date);
        }
        if (FREQ_DAILY.equals(freq)) {
            return true;
        }
        // 未知频次不生成：宁可漏生成也不要用猜的规则批量建单
        log.warn("周期模板频次非法，跳过匹配 freq={} templateId={}", freq, template.getId());
        return false;
    }

    /**
     * 复用已解析日期配置的匹配判定，供 {@link #expand} 逐日推进时调用。
     *
     * <p>与 {@link #matchesOn} 同口径，只是把解析好的集合接过来：
     * 展开要连续判定最多 {@code MAX_EXPAND_DAYS} 天，逐日重解析 jsonb 是纯浪费。
     * 方法名刻意不叫 matchesOn——同名重载会让调用处出现歧义警告。
     */
    private boolean matchByRule(FeRsvRecurringTemplate template, LocalDate date,
                                Set<Integer> weekDays, Set<Integer> monthDays) {
        if (template == null || date == null) {
            return false;
        }
        LocalDate startDate = startDateOf(template);
        if (startDate == null || date.isBefore(startDate)) {
            return false;
        }
        String freq = template.getFreq();
        if (FREQ_WEEKLY.equals(freq)) {
            return weekDays.contains(date.getDayOfWeek().getValue());
        }
        if (FREQ_MONTHLY.equals(freq)) {
            return matchesMonthly(monthDays, date);
        }
        // daily 与未知频次都在这里收口：未知频次返回 false 等同于不生成。
        // 频次非法已由公开的 matchesOn 打过告警，循环内不重复刷日志
        return FREQ_DAILY.equals(freq);
    }

    /**
     * 是否已到结束条件。
     *
     * <p><b>次数与截止日取先到者</b>：用户同时给了 repeatCount 与 endDate 时，
     * 任何一方到达都该停。只看「反正还没到截止日」会让用户设的次数被无视，
     * 一直生成到截止日为止。
     *
     * @param template 模板
     * @param date     待判定日期
     * @return 已结束返回 true
     */
    public boolean reachedEnd(FeRsvRecurringTemplate template, LocalDate date) {
        LocalDate startDate = startDateOf(template);
        if (startDate == null || date == null) {
            return true;
        }
        LocalDate end = realEndDateOf(template);
        if (end != null && date.isAfter(end)) {
            return true;
        }
        int repeatCount = template.getRepeatCount() == null ? 0 : template.getRepeatCount();
        if (repeatCount <= 0) {
            // 0 表示不限次数，只受截止日约束
            return false;
        }
        // 算「起始日到 date（含）之前」已命中多少期，达到 repeatCount 就不再生成
        return countMatched(template, startDate, date.minusDays(1)) >= repeatCount;
    }

    /**
     * 从 from 起还允许展开多少期。
     */
    private int remainingCount(FeRsvRecurringTemplate template, LocalDate from) {
        Integer repeatCount = template.getRepeatCount();
        if (repeatCount == null || repeatCount <= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, repeatCount - countMatched(template, startDateOf(template), from.minusDays(1)));
    }

    /**
     * 精确统计 [from, to] 闭区间内命中模板的日期数。
     *
     * <p>按频次直接算而不是逐日累加：weekly 只需按 7 个星期值各算一次出现次数，
     * monthly 只需按配置的日期各扫一遍月份，复杂度与区间长度无关。
     * 逐日累加在「起始于三年前、每周一次」的模板上要循环一千多天，
     * 而每日补齐每轮都会对每条模板调一次 reachedEnd，白白把定时任务拖慢。
     *
     * @return 命中期数；区间非法返回 0
     */
    public int countMatched(FeRsvRecurringTemplate template, LocalDate from, LocalDate to) {
        LocalDate startDate = startDateOf(template);
        if (startDate == null || from == null || to == null || to.isBefore(from)) {
            return 0;
        }
        LocalDate begin = from.isBefore(startDate) ? startDate : from;
        if (to.isBefore(begin)) {
            return 0;
        }
        String freq = template.getFreq();
        if (FREQ_DAILY.equals(freq)) {
            return (int) Math.min(ChronoUnit.DAYS.between(begin, to) + 1, Integer.MAX_VALUE);
        }
        if (FREQ_WEEKLY.equals(freq)) {
            return countWeekly(weekDaysOf(template), begin, to);
        }
        if (FREQ_MONTHLY.equals(freq)) {
            return countMonthly(template, begin, to);
        }
        return 0;
    }

    /**
     * 统计区间内落在指定星期上的天数。
     *
     * <p>逐个星期算「区间内第一个该星期的日期 + 每 7 天一次」，避免逐日循环。
     */
    private int countWeekly(Set<Integer> weekDays, LocalDate from, LocalDate to) {
        long total = 0;
        for (Integer dayOfWeek : weekDays) {
            // (目标星期 - 起始星期 + 7) % 7 得到向后推进到首个该星期的天数
            long offset = Math.floorMod(dayOfWeek - from.getDayOfWeek().getValue(), 7);
            LocalDate first = from.plusDays(offset);
            if (first.isAfter(to)) {
                continue;
            }
            total += ChronoUnit.DAYS.between(first, to) / 7 + 1;
        }
        return (int) Math.min(total, Integer.MAX_VALUE);
    }

    /**
     * 统计区间内命中配置日期的期数。
     *
     * <p>逐月推进而不是逐日：一个月最多贡献 1 期（配置多个日期时另计），
     * 逐日推进在长区间上要循环上千次。
     *
     * <p><b>同月内收口后落到同一天的日号必须去重</b>：配置 {@code [28,30,31]} 时
     * 二月只有 28 天，三个日号收口后都是 28 号。挨个累加会把一个月算成 3 期，
     * 而 {@link #matchesOn} 对 2 月 28 日只判一次命中——两个口径打架，
     * 高估的期数会让 {@link #reachedEnd} 提前认定 repeatCount 已用尽而少生成。
     */
    private int countMonthly(FeRsvRecurringTemplate template, LocalDate from, LocalDate to) {
        Set<Integer> monthDays = monthDaysOf(template);
        long total = 0;
        // 从 from 所在月开始扫，结束月取to 所在月
        LocalDate cursor = from.withDayOfMonth(1);
        LocalDate last = to.withDayOfMonth(1);
        // 每月一个独立的收口日号集合：不同月份撞到同一个日号时各自都该计，
        // 所以每月先clear 再填，而不是跨月共用一个集合
        Set<Integer> effectiveDays = new LinkedHashSet<>();
        while (!cursor.isAfter(last)) {
            effectiveDays.clear();
            for (Integer day : monthDays) {
                // 配置 31 号而当月只有 30 天时收口到当月最后一天，
                // 与 matchesMonthly 的「每月 31 号 = 每月最后一天」口径保持一致。
                // 同月内多个日号收口到同一天时只计一次（见下方 effectiveDays 去重）
                effectiveDays.add(Math.min(day, cursor.lengthOfMonth()));
            }
            for (Integer effectiveDay : effectiveDays) {
                LocalDate target = cursor.withDayOfMonth(effectiveDay);
                if (!target.isBefore(from) && !target.isAfter(to)) {
                    total++;
                }
            }
            cursor = cursor.plusMonths(1);
        }
        return (int) Math.min(total, Integer.MAX_VALUE);
    }

    /**
     * monthly 规则下某天是否命中。
     *
     * <p><b>短月收口的口径</b>：配置日 d 大于当月天数时，落在当月最后一天。
     * 用户配 {@code [31]} 时 2 月应命中 28 日——这是「每月最后一天」的常见意图，
     * 不收口的话用户会看到「配了每月 31 号，二月四月都没生成」而不知原因。
     *
     * <p>判定写成「日号精确命中」或「今天是当月最后一天且配置里有更大的日号」两条，
     * 而不是在数值上做替换：把 31 换成 28 再去 contains(28) 永远查不到，
     * 配置里根本没有 28 这个值。
     */
    private boolean matchesMonthly(Set<Integer> monthDays, LocalDate date) {
        if (monthDays.contains(date.getDayOfMonth())) {
            return true;
        }
        if (date.getDayOfMonth() != date.lengthOfMonth()) {
            return false;
        }
        int lastDay = date.lengthOfMonth();
        for (Integer day : monthDays) {
            if (day > lastDay) {
                return true;
            }
        }
        return false;
    }

    /**
     * 生效星期集合。
     *
     * <p>没配时退化成「每周一」而不是「每天」：weekly 语义上必须有星期约束，
     * 空配置更可能是漏配，按每天跑会凭空多出 6 倍预约单。
     */
    private Set<Integer> weekDaysOf(FeRsvRecurringTemplate template) {
        Set<Integer> weekDays = parseIntList(template.getWeekDays(), 1, 7);
        if (weekDays.isEmpty()) {
            weekDays = Set.of(DayOfWeek.MONDAY.getValue());
        }
        return weekDays;
    }

    /**
     * 生效日期集合，没配时退化成「每月 1 号」。
     */
    private Set<Integer> monthDaysOf(FeRsvRecurringTemplate template) {
        Set<Integer> monthDays = parseIntList(template.getMonthDays(), 1, 31);
        if (monthDays.isEmpty()) {
            monthDays = Set.of(1);
        }
        return monthDays;
    }

    private LocalDate startDateOf(FeRsvRecurringTemplate template) {
        if (template == null || template.getStartDate() == null) {
            return null;
        }
        return template.getStartDate().toLocalDate();
    }

    /**
     * 真实截止日，未配置返回 null。
     */
    private LocalDate realEndDateOf(FeRsvRecurringTemplate template) {
        return template.getEndDate() == null ? null : template.getEndDate().toLocalDate();
    }

    /**
     * 解析 jsonb 整数数组，越界值丢弃。
     *
     * <p>非法 JSON 返回空集合而不抛异常：week_days/month_days 是运营在后台随手配的，
     * 配坏了不该让整轮生成停摆，退化成默认值比抛异常更可接受，
     * 真正该拦的是 create/update 时的参数校验。
     */
    private Set<Integer> parseIntList(String json, int min, int max) {
        Set<Integer> result = new LinkedHashSet<>();
        if (json == null || json.isBlank()) {
            return result;
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(json);
        } catch (Exception ex) {
            log.warn("周期模板日期配置不是合法 JSON，按默认值处理 json={}", json);
            return result;
        }
        if (!node.isArray()) {
            log.warn("周期模板日期配置不是数组，按默认值处理 json={}", json);
            return result;
        }
        for (JsonNode item : node) {
            if (item == null || !item.canConvertToInt()) {
                continue;
            }
            int value = item.asInt();
            if (value >= min && value <= max) {
                result.add(value);
            }
        }
        return result;
    }
}
