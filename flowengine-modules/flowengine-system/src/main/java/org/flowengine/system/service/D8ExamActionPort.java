package org.flowengine.system.service;

import org.flowengine.system.domain.SysD8ExamGovernance;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** D8 考试治理能力端口（AI 阅卷建议、人工复核发布、防作弊标记）。 */
public interface D8ExamActionPort {

    Map<String, Object> aiGrade(Long examId, Long answerSheetId, BigDecimal aiScore, String requestKey);

    Map<String, Object> reviewScore(Long examId, Long answerSheetId, BigDecimal humanScore,
                                    boolean publish, String requestKey);

    Map<String, Object> flagCheat(Long examId, Long answerSheetId, String reason, String requestKey);

    List<SysD8ExamGovernance> query(Long examId, String status);
}
