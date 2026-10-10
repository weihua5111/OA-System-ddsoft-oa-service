package org.flowengine.okr.application.job;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.flowengine.okr.domain.entity.FeOkrCycle;
import org.flowengine.okr.domain.entity.FeOkrKeyResult;
import org.flowengine.okr.domain.enums.CycleStatusEnum;
import org.flowengine.okr.domain.repository.FeOkrCheckinRepository;
import org.flowengine.okr.domain.repository.FeOkrCycleRepository;
import org.flowengine.okr.domain.repository.FeOkrKeyResultRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 打卡漏填提醒（方案 §4 M4 第 5 项）。
 *
 * <p>20261010-chenweihua：本类<b>只计算「谁漏了」，不发送通知</b>。
 * 通知渠道（站内信 / 邮件 / IM）属基础设施细节，且会随组织习惯变化；
 * 把「漏填名单」算出来并返回，让调用方（定时任务或管理端点）决定怎么触达，
 * 这样换通知方式时本类一行不用改。
 *
 * <p>依赖方向刻意保持单向：本类在 application 层，只注入 domain 的仓储端口。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CheckinReminderJob {

    private final FeOkrCycleRepository cycleRepository;
    private final FeOkrKeyResultRepository keyResultRepository;
    private final FeOkrCheckinRepository checkinRepository;

    /**
     * 计算某周期某周的漏填名单。
     *
     * <p>20261010-chenweihua：判定口径是「该 KR 的负责人本周没有打卡记录」。
     * 不去比对 cycleWeek 与「当前是第几周」——补卡是允许的，
     * 漏填提醒只应提醒<b>本周尚未填</b>，而不是断言「你这周肯定漏了」。
     *
     * @param cycleId   周期主键
     * @param cycleWeek 第几周
     * @return 漏填名单（KR 维度）
     */
    public List<ReminderItem> findMissing(Long cycleId, Integer cycleWeek) {
        if (cycleId == null) {
            throw new IllegalArgumentException("周期 id 不能为空");
        }
        if (cycleWeek == null || cycleWeek < 1) {
            throw new IllegalArgumentException("打卡周次必须大于 0");
        }
        FeOkrCycle cycle = cycleRepository.selectById(cycleId);
        if (cycle == null || CycleStatusEnum.ARCHIVED.getCode().equals(cycle.getStatus())) {
            // 归档周期不再提醒：给已归档的周期发催填只会制造噪音（也填不进去）
            return List.of();
        }

        List<FeOkrKeyResult> krs = keyResultRepository.selectByCycleId(cycleId);
        if (krs.isEmpty()) {
            return List.of();
        }

        List<FeOkrCheckin> checkins = checkinRepository.selectByCycleAndWeek(cycleId, cycleWeek);
        Set<Long> checkedKrIds = new HashSet<>(checkins.size());
        for (FeOkrCheckin c : checkins) {
            checkedKrIds.add(c.getKeyResultId());
        }

        List<ReminderItem> missing = new ArrayList<>();
        for (FeOkrKeyResult kr : krs) {
            if (kr.getOwnerId() == null) {
                // 没有负责人就不知道该提醒谁：这是数据问题，交给管理侧修，不是提醒事项
                continue;
            }
            if (!checkedKrIds.contains(kr.getId())) {
                missing.add(new ReminderItem(kr.getId(), kr.getTitle(), kr.getOwnerId(),
                        kr.getDeptId(), cycleWeek));
            }
        }
        return missing;
    }

    /**
     * 计算当前周期本周的漏填名单。
     *
     * <p>20261010-chenweihua：当前周次由「今天距周期开始日的天数 ÷ 7」向上取整得出，
     * 与 CycleApplicationService.calcWeekCount 的算法保持一致（同为 ceil），
     * 避免周次在两处出现差一。
     */
    public List<ReminderItem> findMissingForCurrentCycle() {
        FeOkrCycle cycle = cycleRepository.selectCurrent();
        if (cycle == null) {
            log.debug("未设置当前周期，跳过漏填提醒");
            return List.of();
        }
        if (cycle.getStartDate() == null) {
            log.warn("当前周期 {} 未设置开始日期，无法推算周次，跳过漏填提醒", cycle.getId());
            return List.of();
        }
        int week = currentWeek(cycle.getStartDate());
        if (cycle.getWeekCount() != null && cycle.getWeekCount() > 0 && week > cycle.getWeekCount()) {
            // 周期已结束：不再提醒（否则会提醒一个已经过完的周期）
            return List.of();
        }
        return findMissing(cycle.getId(), week);
    }

    /**
     * 由周期开始日推算今天属于第几周。
     * 20261010-chenweihua：向上取整且最小为 1——周期第一天即第 1 周，
     * 用 floor 会让第一天算出第 0 周，与「周次必须 ≥1」的校验直接冲突。
     */
    private int currentWeek(LocalDate startDate) {
        long days = ChronoUnit.DAYS.between(startDate, LocalDate.now());
        if (days < 0) {
            // 周期还没开始（未来周期）：返回第 1 周，不返回负数
            return 1;
        }
        return (int) (days / 7) + 1;
    }

    /**
     * 漏填项。
     * 20261010-chenweihua：record 而非实体——这是一次计算的产物，不落库，没有生命周期。
     */
    public record ReminderItem(Long keyResultId, String keyResultTitle, Long ownerId,
                               Long deptId, Integer cycleWeek) {
    }
}
