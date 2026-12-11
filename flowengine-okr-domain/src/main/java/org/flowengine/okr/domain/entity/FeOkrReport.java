package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;
import org.flowengine.okr.domain.enums.ConfidenceEnum;
import org.flowengine.okr.domain.enums.RelationSourceTypeEnum;
import org.flowengine.okr.domain.enums.ReportStatusEnum;
import org.flowengine.okr.domain.enums.ReportTypeEnum;

import java.io.Serial;
import java.io.Serializable;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * OKR 报告（fe_okr_report）：目标 / 关键成果的日报、周报、月报、复盘正文。
 *
 * <p>报告是<b>叙述性</b>内容，按 KPTP 五段存（Keep 完成了哪些 / Problem 遇到什么问题 /
 * Try 准备尝试 / 本期未完成 / Plan 下期任务），不带任何指标数值，也不参与 KR 进度与风险计算 ——
 * 那些走 fe_okr_checkin 的打卡读数，两者是两条独立的记录链，同一周可以既打了卡又写了周报。
 *
 * <p>报告挂在哪个对象上由 sourceType + sourceId 决定，语义与 fe_okr_relation 的源对象完全一致
 * （objective / key_result），因此「关联项目、关联日程、关联合同」这类挂接直接复用关联表，
 * 本实体不另存一份关联。objectiveId 与 cycleId 由源对象继承，不接受调用方传入 ——
 * 与 fe_okr_checkin 同一口径，避免一份报告声称自己属于另一条目标。
 *
 * <p>周期定位只有一列 periodStart：day 是当天、week 归一到该周周一（与 fe_okr_checkin.week_start
 * 同口径）、month 归一到当月 1 号、review 是成文日期（复盘按 cycleId 判重，与日期无关）。
 * 不冗余 cycle_week：日 / 月 / 复盘三档都没有周次可填，加一列只服务四分之一的行。
 *
 * <p>reporterName 是<b>仅内存</b>字段，不落库：昵称由 @Translation 走用户缓存翻译，
 * 与 FeOkrObjectiveReply.replierName 同做法，列表全量返回也不会 N+1。
 */
@Data
@Accessors(chain = true)
public class FeOkrReport implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 挂在什么对象上：objective 目标 / key_result 关键成果 */
    private String sourceType;

    /** 源对象 id，按 sourceType 分别对齐 fe_okr_objective.id / fe_okr_key_result.id */
    private Long sourceId;

    /** 归属目标 id（源是 KR 时取其 objectiveId），由服务层从源对象继承 */
    private Long objectiveId;

    /** 归属周期 id，同样从源对象继承；复盘的唯一性按这一列判定 */
    private Long cycleId;

    /** 报告类型：day / week / month / review */
    private String reportType;

    /** 周期锚点日期，写库前按 reportType 归一化 */
    private LocalDate periodStart;

    /** Keep：本期完成了哪些 */
    private String keepText;

    /** Problem：遇到什么问题 */
    private String problemText;

    /** Try：准备尝试什么 */
    private String tryText;

    /** 本期未完成事项 */
    private String unfinishedText;

    /** Plan：下期任务 */
    private String planText;

    /** 作者主观信心度：on_track / at_risk / off_track，可空，不参与 KR 风险趋势统计 */
    private String confidence;

    /** draft 草稿 / submitted 已提交 */
    private String status;

    /** 汇报人昵称（展示字段，<b>无对应表列</b>） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "createBy")
    private String reporterName;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;

    // ==================== 领域规则 ====================

    /** 归属对象 id 必填。 */
    public void requireSourceId() {
        if (sourceId == null) {
            throw new ServiceException("报告归属对象 id 不能为空");
        }
    }

    /** 源类型白名单 + 归一化：库里存小写 code，casing 不统一会让唯一索引把同一条看成两条。 */
    public static String requireSourceType(String raw) {
        if (!RelationSourceTypeEnum.contains(raw)) {
            throw new ServiceException("报告归属类型不支持：" + raw + "，仅支持 objective(目标) / key_result(关键结果)");
        }
        return RelationSourceTypeEnum.ofCode(raw).getCode();
    }

    /** 报告类型白名单 + 归一化。 */
    public static String requireReportType(String raw) {
        if (!ReportTypeEnum.contains(raw)) {
            throw new ServiceException("报告类型不支持：" + raw + "，仅支持 day(日报) / week(周报) / month(月报) / review(复盘)");
        }
        return ReportTypeEnum.ofCode(raw).getCode();
    }

    /** 状态：不传按草稿落，传了必须是受支持的 code。 */
    public static String normalizeStatus(String raw) {
        if (raw == null || raw.isBlank()) {
            return ReportStatusEnum.DRAFT.getCode();
        }
        if (!ReportStatusEnum.contains(raw)) {
            throw new ServiceException("报告状态不支持：" + raw + "，仅支持 draft(草稿) / submitted(已提交)");
        }
        return ReportStatusEnum.ofCode(raw).getCode();
    }

    /** 信心度可空（报告里它只是作者的主观附注，不像打卡那样是必答项）；非空时归一化成小写 code。 */
    public static String normalizeConfidence(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        for (ConfidenceEnum item : ConfidenceEnum.values()) {
            if (item.getCode().equalsIgnoreCase(raw)) {
                return item.getCode();
            }
        }
        throw new ServiceException("非法信心度：" + raw);
    }

    /**
     * 周期锚点归一化：把用户随手填的任何一天折算成该粒度的起点，写进 period_start。
     * 不归一化就不可能靠数据库拦住重复：用户今天写「11 月周报」填 11-10、明天又填 11-13，
     * 两个日期两条行，唯一索引形同虚设。折算后同周同月天然撞键。
     * 复盘例外：它的周期由 cycle_id 判定，period_start 只记成文日期，不传就是今天。
     */
    public static LocalDate resolvePeriod(String reportType, LocalDate raw) {
        ReportTypeEnum type = ReportTypeEnum.ofCode(reportType);
        if (type == ReportTypeEnum.REVIEW) {
            LocalDate written = raw == null ? LocalDate.now() : raw;
            assertNotFuture(written, type);
            return written;
        }
        if (raw == null) {
            throw new ServiceException("报告周期不能为空");
        }
        LocalDate anchored = switch (type) {
            // 周报对齐周一，与 fe_okr_checkin.week_start 同口径，两边能按日期直接对上
            case WEEK -> raw.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> raw.withDayOfMonth(1);
            // 日报本来就是这一天；四档之外的类型不存在，兜底按日处理
            default -> raw;
        };
        assertNotFuture(anchored, type);
        return anchored;
    }

    /**
     * 不许预写未来的报告：日报写到明年，列表会凭空多出一堆没发生的周期，
     * 而且「今天」这份还得等明年才能补——唯一约束是按周期占坑的，坑被未来占掉就更写不了。
     */
    private static void assertNotFuture(LocalDate periodStart, ReportTypeEnum type) {
        if (periodStart.isAfter(LocalDate.now())) {
            throw new ServiceException("不能预写未来的" + type.getLabel() + "：" + periodStart);
        }
    }

    /** 已提交的报告重复提交视为非法——静默幂等会让前端漏掉「这份早就交过了」这个信息。 */
    public void requireNotSubmitted() {
        if (ReportStatusEnum.SUBMITTED.getCode().equals(status)) {
            throw new ServiceException("该报告已提交，无需重复提交");
        }
    }

    /** 提交落状态。修改人由调用方按登录态回填。 */
    public void markSubmitted() {
        this.status = ReportStatusEnum.SUBMITTED.getCode();
    }

    /**
     * 正文五段整体覆盖：传 null 就是把这段清空，仓储层的 update 显式列了字段、不会跳过 null。
     * 归属、类型、周期、信心度、状态不在此列——各有专用入口。
     */
    public void applyContentFrom(FeOkrReport patch) {
        this.keepText = patch.getKeepText();
        this.problemText = patch.getProblemText();
        this.tryText = patch.getTryText();
        this.unfinishedText = patch.getUnfinishedText();
        this.planText = patch.getPlanText();
    }
}
