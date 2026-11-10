package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261110-chenweihua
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
}
