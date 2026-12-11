package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;

/**
 * 考试管理-exam_score 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_score")
public class ExamScore extends ExamBaseEntity {

    /** 考试ID */
    private Long examId;

    /** 考生ID */
    private Long candidateId;

    /** 会话ID */
    private Long sessionId;

    /** 成绩状态 */
    private String status;

    /** 总分 */
    private BigDecimal totalScore;

    /**
     * 20261212-chenweihua：申诉提交守卫自成绩服务收进实体——校验顺序违纪→公布状态→理由，
     * 文案逐字保留（前端按文案提示，改字等于改对外表现）。
     */
    public static void requireAppealable(boolean disqualified, String status, String reason) {
        if (disqualified) {
            throw new ServiceException("违纪成绩不可申诉");
        }
        if (!"published".equals(status) && !"adjusted".equals(status)) {
            throw new ServiceException("成绩公布后才能申诉");
        }
        if (reason == null || reason.isBlank()) {
            throw new ServiceException("申诉理由必填");
        }
    }

    /** 20261212-chenweihua：复核输入守卫——理由先于新分；申诉状态机校验留调用方（各入口文案不同） */
    public static void requireDecisionInput(String action, Double newScore, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new ServiceException("复核理由必填");
        }
        if ("adjust".equals(action) && newScore == null) {
            throw new ServiceException("改判必须填写新分");
        }
    }

    /** 统分结果：主观合计 / 两位小数总分 / 及格 / 是否全部阅完 */
    public record FinalTotals(double subjectiveScore, double totalScore, boolean passed, boolean allGraded) {
    }

    /**
     * 20261212-chenweihua：统分自成绩服务收进实体——主观按任务分求和（缺分记 0），
     * 总分四舍五入两位小数，及格线含等号；无 pending 即全部阅完（空任务集视为阅完，与原 finalizeScore 一致）。
     */
    public static FinalTotals finalizeTotals(double objectiveScore, List<? extends JsonNode> tasks, double passScore) {
        double subjective = 0;
        boolean allGraded = true;
        for (JsonNode t : tasks) {
            subjective += t.path("score").asDouble(0);
            if ("pending".equals(t.path("status").asText())) {
                allGraded = false;
            }
        }
        double totalScore = Math.round((objectiveScore + subjective) * 100) / 100.0;
        return new FinalTotals(subjective, totalScore, totalScore >= passScore, allGraded);
    }
}
