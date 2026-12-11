package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.flowengine.exam.domain.rule.PaperRule;

/**
 * 考试管理-exam_session 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_session")
public class ExamSession extends ExamBaseEntity {

    /** 考试ID */
    private Long examId;

    /** 考生ID */
    private Long candidateId;

    /** 会话状态 */
    private String status;

    /** 20261212-chenweihua：入场截止时间自入场服务收进实体——「开始+时长」与考试结束取较早；结束缺失(<=0)只按时长 */
    public static long deadline(long now, long durationMinutes, long endMillis) {
        return Math.min(now + durationMinutes * 60_000, endMillis > 0 ? endMillis : Long.MAX_VALUE);
    }

    /**
     * 20261212-chenweihua：题目乱序自入场服务收进实体——Fisher-Yates + mulberry32，
     * 复用 PaperRule.seededRng（与组卷/选项乱序同一随机源），同种子可复现；不改入参列表。
     */
    public static List<JsonNode> shuffleQuestions(List<JsonNode> questions, long seed) {
        List<JsonNode> arr = new ArrayList<>(questions);
        IntFunction<Double> rng = PaperRule.seededRng(seed);
        for (int i = arr.size() - 1; i > 0; i--) {
            int j = (int) Math.floor(rng.apply(0) * (i + 1));
            JsonNode tmp = arr.get(i);
            arr.set(i, arr.get(j));
            arr.set(j, tmp);
        }
        return arr;
    }
}
