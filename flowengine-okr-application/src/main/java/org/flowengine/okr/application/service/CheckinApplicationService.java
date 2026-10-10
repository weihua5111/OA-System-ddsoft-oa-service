package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.enums.KrDirectionEnum;
import org.flowengine.okr.domain.enums.KrMetricTypeEnum;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.flowengine.okr.domain.service.ProgressCalculator;
import org.flowengine.okr.domain.service.ScoringEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 打卡应用服务（方案 §4 M4，6 项：周打卡、补卡、信心度、阻塞登记、漏填提醒、打卡历史）。
 *
 * <p>20261010-chenweihua：<b>本类是 KR 进度的唯一合法写入口</b>。
 * 全系统只有 {@link #submit} 与 {@link #updateCurrentValue} 能改
 * {@code fe_okr_key_result.current_value}，再由它推算 progress 与建议分。
 * 任务完成、项目进度都只是只读展示，永远流不到这里。
 *
 * <p>为什么把「回写 KR」和「写打卡」放在同一事务：打卡记录与 KR 当前值一旦不一致，
 * 看板上就会出现「历史打卡说 60，KR 说 30」的分裂，且没有自愈路径。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckinApplicationService {

    private final FeOkrCheckinRepository checkinRepository;
    private final FeOkrCycleRepository cycleRepository;
    private final FeOkrKeyResultRepository keyResultRepository;

    /**
     * 提交周打卡。
     *
     * <p>20261010-chenweihua：校验顺序刻意从「便宜且确定性高」到「贵」——
     * 先判空、再判周次、再查库。这样绝大多数错误输入不触发任何 DB 往返。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(FeOkrCheckin checkin) {
        if (checkin == null) {
            throw new ServiceException("打卡信息不能为空");
        }
        if (checkin.getKeyResultId() == null) {
            throw new ServiceException("打卡必须指定关键结果");
        }
        validateWeek(checkin.getCycleWeek());

        FeOkrKeyResult kr = keyResultRepository.selectById(checkin.getKeyResultId());
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }

        FeOkrCycle cycle = requireCycle(kr.getCycleId(), checkin.getCycleWeek());
        // 归档周期是只读快照：允许补卡会让已封存的评分与排名发生变动
        if (CycleStatusEnum.ARCHIVED.getCode().equals(cycle.getStatus())) {
            throw new ServiceException("周期已归档，不能再打卡");
        }
        if (checkin.getCycleWeek() > cycle.getWeekCount() && cycle.getWeekCount() > 0) {
            throw new ServiceException("打卡周次超出周期范围（共 " + cycle.getWeekCount() + " 周）");
        }

        // 同一 KR 同一周只有一条：否则「本周达成度」会有多种读数
        FeOkrCheckin exist = checkinRepository.selectByKrAndWeek(checkin.getKeyResultId(), checkin.getCycleWeek());
        if (exist != null) {
            throw new ServiceException("该关键结果本周已打卡，请修改原记录而不是重复打卡");
        }

        validateMetricValue(kr, checkin);
        validateConfidence(checkin.getConfidence());

        // 继承关系由 KR 决定，不接受调用方传入，避免打卡挂到别的 O/周期下
        checkin.setObjectiveId(kr.getObjectiveId());
        checkin.setCycleId(kr.getCycleId());
        checkin.setDelFlag("0");
        if (checkin.getCheckinDate() == null) {
            checkin.setCheckinDate(LocalDate.now());
        }
        if (!StringUtils.hasText(checkin.getBlockerFlag())) {
            checkin.setBlockerFlag("0");
        }
        if (checkin.getOwnerId() == null) {
            checkin.setOwnerId(kr.getOwnerId());
        }
        checkin.setDeptId(checkin.getDeptId() == null ? kr.getDeptId() : checkin.getDeptId());

        Long id = checkinRepository.insert(checkin);
        backfillKeyResult(kr, checkin.getCurrentValue());
        return id;
    }

    /**
     * 修正已提交打卡的指标值（改错数、补录实测值）。
     *
     * <p>20261010-chenweihua：只允许改 currentValue 与描述性字段，<b>不允许改周次</b>——
     * 改周次等于把一条记录搬进另一周的统计，会让两周的历史都变，且没有审计痕迹。
     * 真要换周次应当删掉重打（留下删除记录）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateCurrentValue(Long checkinId, BigDecimal currentValue) {
        if (checkinId == null) {
            throw new ServiceException("打卡 id 不能为空");
        }
        FeOkrCheckin exist = checkinRepository.selectById(checkinId);
        if (exist == null) {
            throw new ServiceException("打卡记录不存在或已删除");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(exist.getKeyResultId());
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }
        validateMetricValue(kr, new FeOkrCheckin().setCurrentValue(currentValue));

        exist.setCurrentValue(currentValue);
        checkinRepository.update(exist);
        backfillKeyResult(kr, currentValue);
    }

    /**
     * 更新打卡的文字与信心度（不改指标值）。
     * 20261010-chenweihua：与 updateCurrentValue 分开是因为二者风险不同——
     * 改数值会牵动评分，改描述不会。合成一个方法会让「只改描述」也走上重算评分的路径。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateNarrative(Long checkinId, String confidence, String progressDesc) {
        if (checkinId == null) {
            throw new ServiceException("打卡 id 不能为空");
        }
        FeOkrCheckin exist = checkinRepository.selectById(checkinId);
        if (exist == null) {
            throw new ServiceException("打卡记录不存在或已删除");
        }
        if (StringUtils.hasText(confidence)) {
            validateConfidence(confidence);
            exist.setConfidence(confidence);
        }
        exist.setProgressDesc(progressDesc);
        checkinRepository.update(exist);
    }

    /** 查某 KR 的打卡历史，按周次升序（打卡日历按周排列） */
    public List<FeOkrCheckin> history(Long keyResultId) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        return checkinRepository.selectByKeyResultId(keyResultId).stream()
                .sorted(Comparator.comparing(FeOkrCheckin::getCycleWeek,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * 最新信心度。
     * 20261010-chenweihua：返回 Optional 而非 null 或抛异常——
     * 「还没打过卡」是完全正常的状态（周期刚开始），调用方不应为此写 try/catch。
     */
    public Optional<String> latestConfidence(Long keyResultId) {
        return checkinRepository.selectByKeyResultId(keyResultId).stream()
                .filter(c -> StringUtils.hasText(c.getConfidence()))
                .max(Comparator.comparing(FeOkrCheckin::getCycleWeek,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(FeOkrCheckin::getConfidence);
    }

    /** 分页查打卡 */
    public PageResult<FeOkrCheckin> page(int pageNum, int pageSize, Long cycleId,
                                         Long keyResultId, Long ownerId) {
        return checkinRepository.selectPage(pageNum, pageSize, cycleId, keyResultId, ownerId);
    }

    /**
     * 打卡日历（方案 §4 M4 第 3 项）。
     *
     * <p>20261010-chenweihua：日历必须<b>铺满周期全部周次</b>，未打卡的周次也要占格。
     * 只返回有打卡的周次会让日历变成一份普通列表——日历的价值恰恰在于
     * 「一眼看出第 4、7、9 周是空的」，缺格会让使用者误以为那几周不存在。
     *
     * <p>未打卡格子的指标值刻意返回 {@code null} 而不是 0：0 是一个合法读数
     * （本期真的做到 0），用它表示「没填」会让两者无法区分。
     *
     * @param keyResultId KR 主键
     * @return 按周次升序的格子列表；整周期一格的默认入口见重载
     */
    public List<CalendarCell> calendar(Long keyResultId) {
        return calendar(keyResultId, null, null);
    }

    /**
     * 打卡日历（可收窄周次区间）。
     *
     * @param keyResultId KR 主键
     * @param weekFrom    起始周次（含）；为 null 时从第 1 周开始
     * @param weekTo      结束周次（含）；为 null 时到周期末（或最后一条打卡所在周）
     */
    public List<CalendarCell> calendar(Long keyResultId, Integer weekFrom, Integer weekTo) {
        if (keyResultId == null) {
            throw new ServiceException("关键结果 id 不能为空");
        }
        FeOkrKeyResult kr = keyResultRepository.selectById(keyResultId);
        if (kr == null) {
            throw new ServiceException("关键结果不存在或已删除");
        }

        List<FeOkrCheckin> history = checkinRepository.selectByKeyResultId(keyResultId);
        Map<Integer, FeOkrCheckin> byWeek = new HashMap<>();
        int maxCheckedWeek = 0;
        for (FeOkrCheckin c : history) {
            if (c.getCycleWeek() == null) {
                continue;
            }
            byWeek.put(c.getCycleWeek(), c);
            maxCheckedWeek = Math.max(maxCheckedWeek, c.getCycleWeek());
        }

        FeOkrCycle cycle = kr.getCycleId() == null ? null : cycleRepository.selectById(kr.getCycleId());
        int totalWeeks = cycle == null || cycle.getWeekCount() == null ? 0 : cycle.getWeekCount();
        if (totalWeeks <= 0) {
            // 周期未设总周数：退化为「按已有打卡的最大周次铺格」，避免返回一张空日历
            totalWeeks = maxCheckedWeek;
        }

        int from = weekFrom == null ? 1 : Math.max(1, weekFrom);
        int to = weekTo == null ? totalWeeks : weekTo;
        if (to < from) {
            return List.of();
        }

        List<CalendarCell> cells = new ArrayList<>();
        for (int week = from; week <= to; week++) {
            FeOkrCheckin hit = byWeek.get(week);
            cells.add(new CalendarCell(week, hit != null,
                    hit == null ? null : hit.getCurrentValue(),
                    hit == null ? null : hit.getConfidence(),
                    hit == null ? null : hit.getCheckinDate()));
        }
        return cells;
    }

    /** 逻辑删除打卡。20261010-chenweihua：删卡不回滚 KR 的 currentValue 是刻意的—— */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        if (id == null) {
            throw new ServiceException("打卡 id 不能为空");
        }
        if (checkinRepository.selectById(id) == null) {
            throw new ServiceException("打卡记录不存在或已删除");
        }
        checkinRepository.deleteById(id);
    }

    // ---------- 内部 ----------

    /**
     * 回写 KR 的当前值、进度与建议分。
     *
     * <p>20261010-chenweihua：三个字段必须一起写。只写 currentValue 不写 progress，
     * 列表页与详情页会显示不同的达成度；不写 score，评分会停留在上一次打卡的旧值。
     */
    private void backfillKeyResult(FeOkrKeyResult kr, BigDecimal currentValue) {
        if (currentValue == null) {
            // 里程碑型 KR 没有数值，打卡只留文字记录，不回写数值字段
            return;
        }
        KrDirectionEnum direction = KrDirectionEnum.ofCode(kr.getDirection());
        kr.setCurrentValue(currentValue);
        kr.setProgress(ProgressCalculator.calcPercent(kr.getStartValue(), kr.getTargetValue(),
                currentValue, direction));
        kr.setScore(ScoringEngine.calcScore(kr.getStartValue(), kr.getTargetValue(),
                currentValue, direction));
        keyResultRepository.update(kr);
    }

    private void validateWeek(Integer cycleWeek) {
        if (cycleWeek == null) {
            throw new ServiceException("打卡周次不能为空");
        }
        if (cycleWeek < 1) {
            throw new ServiceException("打卡周次必须大于 0");
        }
    }

    private FeOkrCycle requireCycle(Long cycleId, Integer cycleWeek) {
        if (cycleId == null) {
            throw new ServiceException("关键结果未关联周期，无法打卡");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null) {
            throw new ServiceException("周期不存在或已删除（周次 " + cycleWeek + "）");
        }
        return cycle;
    }

    /**
     * 数值型 KR 必须有本次指标值。
     * 20261010-chenweihua：里程碑/布尔型跳过——它们的「达成」是打勾而非数值，
     * 强行要求数值会逼用户填 0 或 1，反而污染进度推算。
     */
    private void validateMetricValue(FeOkrKeyResult kr, FeOkrCheckin checkin) {
        KrMetricTypeEnum metricType = KrMetricTypeEnum.ofCode(kr.getMetricType());
        if (metricType == KrMetricTypeEnum.MILESTONE || metricType == KrMetricTypeEnum.BOOLEAN) {
            return;
        }
        if (checkin.getCurrentValue() == null) {
            throw new ServiceException("数值型关键结果必须填写本次指标值");
        }
    }

    private void validateConfidence(String confidence) {
        if (!StringUtils.hasText(confidence)) {
            return;
        }
        for (ConfidenceEnum item : ConfidenceEnum.values()) {
            if (item.getCode().equals(confidence)) {
                return;
            }
        }
        throw new ServiceException("非法信心度：" + confidence);
    }

    /**
     * 打卡日历的一格（一周）。
     * 20261010-chenweihua：record 而非实体——这是一次查询的投影，不落库。
     *
     * @param cycleWeek    第几周
     * @param checked      该周是否已打卡
     * @param currentValue 当周指标值；未打卡为 {@code null}（不填 0，避免与「达成 0」混淆）
     * @param confidence   当周信心度；未打卡为 {@code null}
     * @param checkinDate  打卡日期；未打卡为 {@code null}
     */
    public record CalendarCell(Integer cycleWeek, boolean checked, BigDecimal currentValue,
                               String confidence, LocalDate checkinDate) {
    }
}
