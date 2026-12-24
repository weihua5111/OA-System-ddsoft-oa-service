package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** D8 考试治理记录：AI 评分建议、人工复核成绩与防作弊标记。 */
@Data
@TableName("sys_d8_exam_governance")
public class SysD8ExamGovernance implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long examId;
    private Long paperId;
    private Long answerSheetId;
    private Long candidateId;
    private String action;
    private String status;
    private BigDecimal aiScore;
    private BigDecimal humanScore;
    private BigDecimal scoreDelta;
    private Boolean antiCheatFlag;
    private String reason;
    private String requestKey;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
