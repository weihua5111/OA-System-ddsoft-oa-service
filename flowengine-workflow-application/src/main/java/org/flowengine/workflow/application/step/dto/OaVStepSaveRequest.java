package org.flowengine.workflow.application.step.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 保存OA虚拟步骤请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OaVStepSaveRequest {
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
}