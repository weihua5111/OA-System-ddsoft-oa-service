package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvMaintPlan;
import org.flowengine.reservation.domain.repository.FeRsvMaintPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 巡检 / 预防性维护计划的「生成逻辑」。
 * 20261007-chenweihua：手册 P2-21 明确「定时任务实现归 A5，只提供生成逻辑方法并暴露」，
 * 因此本类不引入任何调度注解，只提供两件事：算出下次生成时间、执行一轮生成。
 *
 * <p><b>为什么下次生成时间必须落库</b>：放内存里的话，多实例部署时每个实例各算各的，
 * 同一台设备会在同一天被生成多批重复工单；且实例重启后内存状态丢失，
 * 该生成的周期会整个漏掉。落库后「这一轮归谁处理」由数据库条件更新裁决，与实例数无关。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaintPlanApplicationService {

    private final FeRsvMaintPlanRepository maintPlanRepository;
    private final ObjectMapper objectMapper;

    /** 单轮最多处理的计划数：一次生成上千个工单会把事务拉得过长，锁持有时间也过长 */
    private static final int DEFAULT_ROUND_LIMIT = 200;
    /** 单计划向前搜索的天数上限：配置写错（如 weekly 却只配了一个早已过去的周几）时兜底 */
    private static final int MAX_LOOKAHEAD_DAYS = 400;

    private static final String FREQ_DAILY = "daily";
    private static final String FREQ_WEEKLY = "weekly";
    private static final String FREQ_MONTHLY = "monthly";
    private static final String FREQ_QUARTERLY = "quarterly";
    private static final String FREQ_YEARLY = "yearly";

    /**
     * 计算计划的下次生成时间。
     *
     * @param plan   计划实体
     * @param from   推算起点（严格晚于它才是「下次」）
     * @return 下次生成时间；无法推算时返回 null（调用方按「不生成」处理）
     */
    public LocalDateTime resolveNextGenerateTime(FeRsvMaintPlan plan, LocalDateTime from) {
        if (plan == null) {
            return null;
        }
        LocalDateTime base = from == null ? LocalDateTime.now() : from;
        String freq = plan.getFreq() == null ? FREQ_DAILY : plan.getFreq();
        return switch (freq) {
            case FREQ_DAILY -> base.plusDays(1);
            case FREQ_WEEKLY -> nextWeekly(plan, base);
            case FREQ_MONTHLY -> nextMonthly(plan, base, 1);
            case FREQ_QUARTERLY -> nextMonthly(plan, base, 3);
            case FREQ_YEARLY -> nextYearly(plan, base);
            default -> {
                // 未知频次不能当成 daily：那样一台本该季度巡检一次的设备会变成每天生成工单，
                // 而巡检工单量一大就没人看了，配置写错的后果比不生成严重得多
                log.warn("维保计划频次无法识别，按不生成处理 freq={} planId={}", freq, plan.getId());
                yield null;
            }
        };
    }

    /**
     * 下次生效的周几。
     *
     * <p>week_days 存的是 ISO 周几（1=周一，7=周日）。未配置时默认周一：
     * 巡检排期最常见的默认值就是工作日首日，且「没配也照常跑」比「不跑」更符合
     * 建了计划就期待它执行的直觉。
     */
    private LocalDateTime nextWeekly(FeRsvMaintPlan plan, LocalDateTime from) {
        Set<Integer> weekDays = parseIntList(plan.getWeekDays(), 1, 7);
        if (weekDays.isEmpty()) {
            weekDays = Set.of(DayOfWeek.MONDAY.getValue());
        }
        LocalDateTime candidate = from.plusDays(1);
        // 连续 7 天必然覆盖全部周几，week_days 非空时一定能命中；
        // 时间部分沿用 from（candidates 由 from 派生，本就不需要再回填）
        for (int i = 0; i < 7 && !weekDays.contains(candidate.getDayOfWeek().getValue()); i++) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    /**
     * 下次生效的月内日。
     *
     * <p><b>月末收口</b>：配置写 31 号而当前月只有 30 天时顺延到当月最后一天，
     * 不顺延会得到一个不存在的日期。相邻月份不会互相累积——
     * 从 from 出发时若 31 号还没到就取 31 号，到了才顺延，避免「2 月生成后，
     * 之后永远停在 28 号」这种越跑越偏的行为。
     */
    private LocalDateTime nextMonthly(FeRsvMaintPlan plan, LocalDateTime from, int monthStep) {
        Set<Integer> monthDays = parseIntList(plan.getMonthDays(), 1, 31);
        if (monthDays.isEmpty()) {
            // 未配日按每月 1 号：比「按今天」更可预期——
            // 按今天的话，计划在 15 号创建后每月都在 15 号跑，运营改不了也说不清
            monthDays = Set.of(1);
        }
        List<Integer> sorted = new ArrayList<>(monthDays);
        sorted.sort(null);

        // monthStep > 1（季度）必须先跨 monthStep 个月再找日号：
        // 若第一轮仍从 from 当月起找，10 月 7 日起的季度巡检会在本月 15 号就生成，
        // 与「每三个月一次」的配置意图完全相反，而且不报错——只是跑得比预期频繁
        LocalDateTime cursor = monthStep > 1 ? from.plusMonths(monthStep) : from;
        // 循环上限按月数算（月均约 28 天），避免配置出「每 31 号」在短月里无限找下去
        for (int monthGuard = 0; monthGuard < MAX_LOOKAHEAD_DAYS / 28; monthGuard++) {
            if (monthGuard > 0) {
                cursor = cursor.plusMonths(monthStep);
            }
            for (int day : sorted) {
                LocalDateTime candidate =
                        atMonthDay(cursor.toLocalDate(), cursor.getMonthValue(), day, cursor.toLocalTime());
                if (candidate.isAfter(from)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    /**
     * 下次生效的年度日期。
     *
     * <p>本表没有 month_days/day_of_year 的语义承载，年频次按「与上次同月同日」推算：
     * 首次运行没有 last_generate_time 时退回 1 月 1 日，
     * 让计划至少在下一个元旦前跑一次，而不是永远不跑。
     */
    private LocalDateTime nextYearly(FeRsvMaintPlan plan, LocalDateTime from) {
        LocalDateTime anchor = plan.getLastGenerateTime();
        int month = anchor == null ? 1 : anchor.getMonthValue();
        int day = anchor == null ? 1 : anchor.getDayOfMonth();
        // 用 LocalDate 构造而不是链式 withXxx：链式写法里 withMonthValue 返回的是 LocalDate，
        // 再接 withDayOfMonth 会因类型不匹配编译不过，且中途丢掉了时刻部分
        LocalDateTime candidate = atMonthDay(from.toLocalDate().withYear(from.getYear()), month, day, from.toLocalTime());
        if (candidate.isAfter(from)) {
            return candidate;
        }
        return atMonthDay(from.toLocalDate().plusYears(1), month, day, from.toLocalTime());
    }

    /**
     * 把日期定到指定月日并带上时刻，日不存在时收口到当月最后一天。
     *
     * <p>先取目标月第一天再设日号：{@code withDayOfMonth(31)} 直接设在 2 月会抛异常，
     * 而 2 月 29 日生成、锚点是 1 月 31 日的场景每年都会遇到。
     */
    private LocalDateTime atMonthDay(LocalDate date, int month, int day, LocalTime time) {
        // 先切月再取 1 号：withDayOfMonth 返回的是 LocalDate，
        // 放在 withMonth 前面会因类型不匹配编译不过。
        // 用 withMonth 而不是 withMonthValue：后者在 JDK 25 的 java.base 里不存在（已 javap 核实），
        // 两者语义完全相同
        LocalDate firstOfMonth = date.withMonth(month).withDayOfMonth(1);
        return firstOfMonth.withDayOfMonth(Math.min(day, firstOfMonth.lengthOfMonth())).atTime(time);
    }

    /**
     * 执行一轮生成。
     *
     * <p>本方法只做「哪些计划本轮该推进」的裁决；<b>实际建单由 A5 的定时任务在拿到
     * {@link #resolveNextGenerateTime} 后调用工单创建接口</b>。这里刻意不引入工单仓储，
     * 免得运行域的建单逻辑还没定下来就把配置域拖下水。
     *
     * <p>每个计划独立事务：某个计划推进失败（比如配置非法导致算不出下次时间）
     * 不能连带已经成功的计划一起回滚，否则一条脏配置能让全公司的巡检工单都停掉。
     *
     * @param dueBefore 生成截止时间
     * @return 本轮成功推进的计划数
     */
    public int runOnce(LocalDateTime dueBefore) {
        return runOnce(dueBefore, DEFAULT_ROUND_LIMIT);
    }

    /**
     * 执行一轮生成（可指定批量上限）。
     *
     * @param dueBefore 生成截止时间
     * @param limit     单轮最多处理条数
     * @return 本轮成功推进的计划数
     */
    public int runOnce(LocalDateTime dueBefore, int limit) {
        LocalDateTime deadline = dueBefore == null ? LocalDateTime.now() : dueBefore;
        int effectiveLimit = Math.max(1, Math.min(limit, DEFAULT_ROUND_LIMIT * 5));
        List<FeRsvMaintPlan> duePlans = maintPlanRepository.listDuePlans(deadline, effectiveLimit);
        if (duePlans.isEmpty()) {
            return 0;
        }
        int advanced = 0;
        for (FeRsvMaintPlan plan : duePlans) {
            if (advanceOne(plan)) {
                advanced++;
            }
        }
        log.info("维保计划生成一轮完成 截止={} 到期计划={} 成功推进={}", deadline, duePlans.size(), advanced);
        return advanced;
    }

    /**
     * 推进单个计划。
     *
     * <p>返回 false 有两种含义，都不该视为异常：一是别的实例已经推进过（影响行数 0），
     * 二是配置非法算不出下次时间。前者是多实例下的正常现象，后者已在算时间时打过告警日志。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean advanceOne(FeRsvMaintPlan plan) {
        if (plan == null || plan.getId() == null) {
            return false;
        }
        LocalDateTime next = resolveNextGenerateTime(plan, LocalDateTime.now());
        if (next == null) {
            return false;
        }
        // 条件更新是唯一的多实例协调点：影响行数为 0 说明这条计划已被别的实例抢先推进，
        // 本实例必须放弃，否则同一个周期会生成两批工单
        int rows = maintPlanRepository.advanceNextGenerateTime(plan.getId(), plan.getNextGenerateTime(), next);
        return rows > 0;
    }

    /**
     * 解析 jsonb 数组为去重整数集合，并夹到合法区间。
     *
     * <p>非法 JSON 返回空集合而不抛异常：week_days/month_days 是运营在后台随手配的，
     * 配坏了不该让整轮生成停摆，退化成「按默认值跑」比抛异常更可接受，
     * 真正需要暴露的问题由 create/update 时的参数校验拦。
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
            log.warn("维保计划日期配置不是合法 JSON，按默认值处理 json={}", json);
            return result;
        }
        if (!node.isArray()) {
            log.warn("维保计划日期配置不是数组，按默认值处理 json={}", json);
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

    // ===== 后台管理 =====

    /**
     * 分页查计划，供后台管理页。
     * 复用到期扫描之外的纯列表场景：管理页要翻页、要按名称/编码搜，
     * 而 listByServiceId/listDuePlans 都不带分页与模糊，另起一个方法避免污染生成逻辑。
     */
    public PageResultVO<FeRsvMaintPlan> page(Integer pageNum, Integer pageSize, String status, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvMaintPlan> result = maintPlanRepository.selectPage(new Page<>(num, size), status, keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    /** 保存计划（新增或更新）。生成相关的 last_generate_time 不在管理页编辑范围，由定时任务维护 */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvMaintPlan plan) {
        if (plan == null) {
            throw new ServiceException("计划不能为空");
        }
        if (StringUtils.isBlank(plan.getName())) {
            throw new ServiceException("计划名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        if (plan.getId() == null) {
            plan.setDelFlag("0");
            plan.setCreateTime(now);
            plan.setUpdateTime(now);
            return maintPlanRepository.insert(plan);
        }
        plan.setUpdateTime(now);
        maintPlanRepository.update(plan);
        return plan.getId();
    }

    /** 逻辑删除计划 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("计划主键不能为空");
        }
        maintPlanRepository.deleteById(id);
    }
}
