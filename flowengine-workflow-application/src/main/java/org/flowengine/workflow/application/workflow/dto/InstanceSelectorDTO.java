package org.flowengine.workflow.application.workflow.dto;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;

/**
 * 实例选择器数据DTO
 * 用于流程实例选择器组件的数据返回
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@AutoMapper(target = InstInfoPO.class)
public class InstanceSelectorDTO {
    private String instId;
    private String name;
    private String processName;
    private String sn;
    private String starter;
    private String starterName;
    private String startTime;
    private String currentStepName;
    private Integer status;
    private String statusName;
    private String urgency;
    private String urgencyName;
    private String businessType;
    private String businessKey;
}