package org.flowengine.workflow.application.step.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 保存OA步骤请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OaStepSaveRequest {
    private Long id;
    private String modelid;
    private String stepid;
    private String name;
    private Integer ordnum;
    private Integer vstepid;
}