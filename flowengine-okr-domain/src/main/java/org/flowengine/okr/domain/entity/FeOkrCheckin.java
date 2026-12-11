package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.okr.domain.enums.CheckinGranularityEnum;
import org.flowengine.okr.domain.enums.ConfidenceEnum;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 每周打卡记录。
 * KR 进度唯一的合法写入口。
 *
 * <p>cycle_week 落库而非按 checkin_date 反算：补卡场景下打卡时间与归属周次必然不一致
 * （周三补上周的卡），反算会把补的卡算进当前周，导致「上周缺卡」的统计永远修不掉。
 *
 * <p>confidence 单独成列而不是从数值推断：「数值在涨但负责人没信心」恰恰是最该被
 * 提前发现的信号，而它与数值方向相反，推断不出来。且信心度<b>不参与考核</b>
 * （方案 §4 M4），只作看板信号。
 */
@Data
@Accessors(chain = true)
public class FeOkrCheckin implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 打卡的「先后序」：周期周次 → 打卡日 → id。
     *
     * <p>开发时间：2026-11-10 作者：chenweihua（审计 B9）。
     * 日打卡落地后，同一个 KR 在同一周内会有多条记录，它们的 {@code cycleWeek} 完全相同，
     * 所以「取最新一条打卡」<b>只比周次是不成立的</b>：
     * {@code Stream.max} 遇到相等元素保留先出现的那个，而 {@code selectByKeyResultId}
     * 按 (cycle_week, id) 升序返回，结果取到的是<b>本周第一次</b>打卡 ——
     * 风险信号与质量看板读到的信心度永远停留在周一，周中恶化看不出来。
     *
     * <p>周次相同比打卡日，日再相同比 id（雪花 id 单调递增，等价于落库先后）。
     * 三段都用 nullsFirst，缺字段的脏数据不会抛 NPE，只是排在最前（= 最旧）。
     */
    public static final Comparator<FeOkrCheckin> BY_SUBMIT_ASC = Comparator
            .comparing(FeOkrCheckin::getCycleWeek, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(FeOkrCheckin::getCheckinDate, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(FeOkrCheckin::getId, Comparator.nullsFirst(Comparator.naturalOrder()));

    private Long id;

    private Long keyResultId;

    /**
     * 本次打卡支撑的计划；NULL 表示只报到 KR。
     * 开发时间：2026-11-10 作者：chenweihua ——「KR 有打卡要关联计划任务」：
     * 该 KR 一旦上了计划层，打卡就必须报到具体计划，否则「进度到 60%」
     * 依然说不清是哪条计划推进的。无计划的 KR（历史数据）不受影响。
     */
    private Long planId;

    /** 本次打卡支撑的任务，须已关联到 planId；可空 */
    private Long taskId;

    private Long objectiveId;

    private Long cycleId;

    /** 归属第几周，落库。日打卡不占周次格子，恒为 0，见 {@code granularity} */
    private Integer cycleWeek;

    /**
     * 打卡粒度：week 周打卡 / day 日打卡，取值见 {@code CheckinGranularityEnum}。
     * 同表两口径靠它区分去重规则——周卡按 (KR, 周次) 唯一，
     * 日卡按 (KR, 打卡日期) 唯一；缺了这一列，一张日卡就会把该周的周卡名额占掉。
     */
    private String granularity;

    private LocalDate checkinDate;

    /** 本次打卡后的指标值，回写 KR.currentValue */
    private BigDecimal currentValue;

    /** on_track / at_risk / off_track */
    private String confidence;

    private String progressDesc;

    /** 1 本次打卡同时登记了阻塞项 */
    private String blockerFlag;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    private Long deptId;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================
    // 这些不变量原先写在 CheckinApplicationService 里，实体只是数据袋。
    // 规则跟着数据走：任何入口提交打卡都过同一套校验。

    /**
     * 日打卡占位周次。cycle_week 列是 NOT NULL DEFAULT 0，
     * 而合法周次永远 ≥1（{@link #requireWeek} 把关），所以 0 天然落进日历铺格、
     * 漏填提醒、周卡查重三处查询的条件之外。用 0 而不是把该列改成可空，是为了
     * 不动存量列定义——改可空会让所有按周取数的地方多一层判空，风险大于收益。
     */
    public static final int DAY_CYCLE_WEEK = 0;

    /** 周卡周次必填且为正整数。日卡不走此校验（它不占周次格子）。 */
    public void requireWeek() {
        if (cycleWeek == null) {
            throw new ServiceException("打卡周次不能为空");
        }
        if (cycleWeek < 1) {
            throw new ServiceException("打卡周次必须大于 0");
        }
    }

    /**
     * 解析打卡粒度。空值按周打卡处理，绝不因为「前端还不知道这个新字段」
     * 而报错——老页面、老调用方、定时任务和存量数据全部按周卡口径提交，不传粒度是常态。
     * 非法值必须明确拒绝：静默按 week 收下会把 "daily" 这种笔误写成周卡，
     * 占掉那一周的周卡名额，症状是「明明打过日卡，本周打卡却提示已打卡」。
     */
    public static CheckinGranularityEnum resolveGranularity(String raw) {
        if (StringUtils.isBlank(raw)) {
            return CheckinGranularityEnum.WEEK;
        }
        if (!CheckinGranularityEnum.contains(raw)) {
            throw new ServiceException("非法打卡粒度：" + raw + "（仅支持 week 周打卡 / day 日打卡）");
        }
        return CheckinGranularityEnum.ofCode(raw);
    }

    /**
     * 信心度只认码表取值；空值放行（信心度可不填，它只作看板信号、不参与考核）。
     */
    public static void validateConfidence(String confidence) {
        if (StringUtils.isBlank(confidence)) {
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
     * 判断这张打卡是不是该 KR「最新的指标读数」，决定它能不能回写 KR.current_value。
     *
     * <p><b>判据是打卡日期，不是 cycle_week，也不是「只有周卡才写」</b>。
     * 无条件覆盖会让补记的过期日卡把周卡报的当前值冲回旧读数，看板、评分、
     * 排名全跟着倒退。按日期比就同时保住两端——今天补今天的日卡照常覆盖周卡，
     * 补记过去的日卡只进历史不改当前值。
     *
     * <p>取「历史最大打卡日期」而不是「最近一次写入的日期」：current_value 语义上是
     * 「截至某天的读数」，只有读数日期能回答「谁更新」；按写入时间判会让补录的旧数据
     * 永远赢，正好把要防的问题反过来。无历史记录（该 KR 首次打卡）视为最新，必须回写，
     * 否则新 KR 会一直停在初始值。
     */
    public static boolean isFreshestReading(List<FeOkrCheckin> krHistory, LocalDate checkinDate) {
        LocalDate latest = krHistory.stream()
                .map(FeOkrCheckin::getCheckinDate)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        return latest == null || !checkinDate.isBefore(latest);
    }

    /**
     * 提交落库前的归属继承与缺省值。
     *
     * <p>继承关系由 KR 决定，不接受调用方传入，避免打卡挂到别的 O/周期下。
     * 落库统一存小写 code：前端传 "DAY" 之类的脏 casing 也不能让库里的取值发散。
     * 日卡刻意不占周次格子（cycle_week 落 {@link #DAY_CYCLE_WEEK}）——日历铺格、
     * 漏填提醒、最新信心度三处存量逻辑都按 cycle_week 取数，日卡带上真实周次
     * 会让「打了 5 张日卡却被判定为本周已汇报」。
     * 缺省只补空：负责人/部门/打卡日/阻塞标记，显式传入的不覆盖。
     */
    public void initForSubmit(FeOkrKeyResult kr, CheckinGranularityEnum granularity) {
        this.objectiveId = kr.getObjectiveId();
        this.cycleId = kr.getCycleId();
        this.delFlag = "0";
        this.granularity = granularity.getCode();
        if (granularity == CheckinGranularityEnum.DAY) {
            this.cycleWeek = DAY_CYCLE_WEEK;
        }
        if (checkinDate == null) {
            this.checkinDate = LocalDate.now();
        }
        if (StringUtils.isBlank(blockerFlag)) {
            this.blockerFlag = "0";
        }
        if (ownerId == null) {
            this.ownerId = kr.getOwnerId();
        }
        this.deptId = deptId == null ? kr.getDeptId() : deptId;
    }
}
