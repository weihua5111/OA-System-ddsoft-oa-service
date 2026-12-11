package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_exam 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_exam")
public class ExamExam extends ExamBaseEntity {

    /** 考试名称 */
    private String name;

    /** 试卷ID */
    private Long paperId;

    /** 考试类型 */
    private String kind;

    /** 生命周期状态 */
    private String status;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /**
     * 20261212-chenweihua：考试码自发布/发证服务收进实体——名称取字母数字前 4 位大写，
     * 无字母数字回退 EXAM；原先名单展开与证书编号两处各写一遍，收成单一来源。
     */
    public static String codePrefix(String name) {
        String code = name.replaceAll("[^A-Za-z0-9]", "");
        return (code.isEmpty() ? "EXAM" : code.substring(0, Math.min(4, code.length()))).toUpperCase();
    }

    /** 20261212-chenweihua：证书考试码 = 考试码 + 考试ID尾两位（不足两位全取），与原 issueCert 口径一致 */
    public static String certCode(String name, String examId) {
        return codePrefix(name) + examId.substring(Math.max(0, examId.length() - 2));
    }

    /** 20261212-chenweihua：出勤率自统计服务收进实体——百分比四舍五入，零名单恒 0 避免除零 */
    public static long attendRate(int relCount, int sessionCount) {
        return relCount == 0 ? 0 : Math.round((double) sessionCount / relCount * 100);
    }
}
