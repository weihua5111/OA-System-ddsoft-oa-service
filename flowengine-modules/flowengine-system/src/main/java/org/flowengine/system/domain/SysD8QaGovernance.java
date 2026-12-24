package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** D8 问答治理记录：AI 回答草稿、重复度、采纳与悬赏结算。 */
@Data
@TableName("sys_d8_qa_governance")
public class SysD8QaGovernance implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long questionId;
    private Long answerId;
    private String action;
    private String status;
    private Integer bountyPoints;
    private Boolean aiGenerated;
    private String aiLabel;
    private BigDecimal duplicateScore;
    private String content;
    private String requestKey;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
