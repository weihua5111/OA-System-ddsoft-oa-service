package org.flowengine.workflow.application.step.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OA步骤 DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OaStepDTO {
    private Long id;
    private String modelid;
    private String stepid;
    private String name;
    private Integer ordnum;
    private Integer vstepid;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}