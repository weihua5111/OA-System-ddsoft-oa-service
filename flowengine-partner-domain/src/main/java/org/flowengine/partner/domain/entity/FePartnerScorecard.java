package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 绩效记分卡（契约 05 卷 §5.3 专项族 performance，表 fe_partner_scorecard）。
 * 20261116-chenweihua：五维评分 → 加权总分 → 绩效等级 → 评分/复核/发布流转。
 *
 * <p>纯 POJO；对外字段以附录 A.100.10 为准
 * （id/partnerId/period/prevPeriod/status/weights/scores/prevScores/scorer/scoredAt/scoreOpinion/
 * reviewer/reviewedAt/reviewOpinion/publisher/publishedAt/publishOpinion/logs）。
 * 日期 yyyy-MM-dd 用 String 承接（未评分/未复核/未发布为 null）。
 *
 * <p><b>weights/scores/prevScores/logs 落 text 列</b>（契约 00 卷 §4：JSON 一律 text），
 * 必须挂 {@link JsonTextSerializer} 输出对象/数组。
 *
 * <p><b>派生字段不落库</b>：total/grade/trend/dimTrends/weightIssue/scored 由服务层按
 * demo 同套阈值计算后填充（契约 §5.3：等级由后端算，前端不自行判定）。
 * 分层联动建议 suggestion 依赖治理分层数据，契约未要求，本期不返回（§5.13）。
 *
 * <p>无归属列：评估流转天然跨部门（demo 种子评分人渠道部、复核人总监），不做 owner 收敛。
 */
@Data
@Accessors(chain = true)
public class FePartnerScorecard implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 本期评估周期（如 2026-Q3） */
    private String period;

    /** 上期（环比基准）；新建为空 */
    private String prevPeriod;

    /** scorecard_status 枚举：scoring / reviewing / published（create 强制 scoring） */
    private String status;

    /** 五维权重 JSON（合计必须为 1） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String weights;

    /** 本期五维得分 JSON（0-100） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String scores;

    /** 上期五维得分 JSON（0-100） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String prevScores;

    /** 评分人（提交评分时取登录昵称） */
    private String scorer;

    /** 评分日期 yyyy-MM-dd */
    private String scoredAt;

    /** 评分意见 */
    private String scoreOpinion;

    /** 复核人（不得与评分人相同） */
    private String reviewer;

    /** 复核日期 yyyy-MM-dd（发布前置：必须非空） */
    private String reviewedAt;

    /** 复核意见 */
    private String reviewOpinion;

    /** 发布人 */
    private String publisher;

    /** 发布日期 yyyy-MM-dd */
    private String publishedAt;

    /** 发布意见 */
    private String publishOpinion;

    /** 流转留痕 ScorecardLog[] JSON 文本 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String logs;

    // ==================== 派生字段（服务层填充，不落库） ====================

    /** 加权总分（Σ 维度分×权重，保留 1 位小数） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal total;

    /** 绩效等级 A/B/C/D/E（阈值 A≥90 B≥80 C≥70 D≥60 E≥0） */
    private String grade;

    /** 总分环比（delta + direction up/flat/down，持平阈值 1 分） */
    private PartnerScorecardTrend trend;

    /** 各维度环比 */
    private Map<String, PartnerScorecardTrend> dimTrends;

    /** 权重异常说明（正常为 null） */
    private String weightIssue;

    /** 是否已评分（任一维度得分 > 0） */
    private Boolean scored;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
