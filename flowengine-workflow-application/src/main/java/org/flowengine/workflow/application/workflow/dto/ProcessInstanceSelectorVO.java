package org.flowengine.workflow.application.workflow.dto;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;

/**
 * 选择器VO (class)
 * 用于实例选择器返回的简化数据
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcessInstanceSelectorVO {
    private String instId;
    private String name;
    private String sn;
    private String starter;
    private String starterName;
    private String procId;
    private String procName;
    private String currentStepName;
    private Integer status;
    private String statusName;
    private String startTime;
    private String urgency;
    private String urgencyName;
}
