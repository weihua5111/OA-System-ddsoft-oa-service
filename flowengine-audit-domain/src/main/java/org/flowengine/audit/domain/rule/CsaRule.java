package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.CsaQuestion;
import org.flowengine.audit.domain.model.enums.CsaSchemeStatus;
import org.flowengine.common.core.exception.ServiceException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

/**
 * CSA 规则（R-CSA-001）：低分阈值判定、完成率口径、方案可编辑性与题目校验。
 * 低分阈值：评分 < 4 判定为低分项，生成缺陷候选。
 */
public final class CsaRule {

    /** 低分阈值：评分低于该值生成缺陷候选 */
    public static final BigDecimal LOW_SCORE_THRESHOLD = new BigDecimal("4");

    private static final Set<String> METHODS = Set.of("QUESTIONNAIRE", "WORKSHOP", "INTERVIEW", "SELF_ASSESSMENT");

    private CsaRule() {
    }

    /** 评分 < 4 即为低分项（评分缺失视为非低分，由填报校验另行拦截）。 */
    public static boolean isLowScore(BigDecimal score) {
        return score != null && score.compareTo(LOW_SCORE_THRESHOLD) < 0;
    }

    /** 完成率 / 复核率口径：已完成数 / 范围总数，返回 0–100 百分比，保留一位小数；总数为 0 时返回 100。 */
    public static BigDecimal rate(int part, int total) {
        if (total <= 0) {
            return new BigDecimal("100.0");
        }
        double value = Math.round(part * 1000.0 / total) / 10.0;
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP);
    }

    /** 方案处于草稿 / 进行中才可编辑；已完成 / 已关闭不可改。 */
    public static void assertEditable(String status) {
        CsaSchemeStatus st = CsaSchemeStatus.fromCode(status);
        if (st == null) {
            throw new ServiceException("AUD-CSA-400 方案状态非法", 400);
        }
        if (st == CsaSchemeStatus.COMPLETED || st == CsaSchemeStatus.CLOSED) {
            throw new ServiceException("AUD-CSA-409 已完成 / 已关闭的方案不可编辑", 409);
        }
    }

    public static void validateSchemeMethod(String method) {
        if (method != null && !method.isBlank() && !METHODS.contains(method)) {
            throw new ServiceException("AUD-CSA-400 自评方法仅支持 QUESTIONNAIRE/WORKSHOP/INTERVIEW/SELF_ASSESSMENT", 400);
        }
    }

    public static void validateQuestion(CsaQuestion question) {
        if (question == null) {
            throw new ServiceException("AUD-CSA-404 题目不存在", 404);
        }
        if (isBlank(question.getTitle())) {
            throw new ServiceException("AUD-CSA-400 题面不能为空", 400);
        }
        if (isBlank(question.getDimension())) {
            throw new ServiceException("AUD-CSA-400 题目维度不能为空", 400);
        }
        BigDecimal weight = question.getWeight();
        if (weight == null || weight.signum() < 0 || weight.compareTo(new BigDecimal("10")) > 0) {
            throw new ServiceException("AUD-CSA-400 题目权重须在 0~10 之间", 400);
        }
    }

    /** 答卷评分取值域：1–5 整数或一位小数。 */
    public static void assertScoreValid(BigDecimal score) {
        if (score == null || score.signum() < 1 || score.compareTo(new BigDecimal("5")) > 0) {
            throw new ServiceException("AUD-CSA-400 评分须在 1~5 之间", 400);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
