package org.flowengine.workflow.application.step.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OA虚拟步骤 DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OaVStepDTO {
    private Long id;
    private String modelid;
    private String stepid;
    private Integer vstepid;
    private String vstepname;
    private String type;
    private String conditionExpr;
    private String assignType;
    private String assignValue;
    private String stepConfig;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}