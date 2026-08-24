package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 流程排名VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class WorkflowRankingVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 流程定义ID */
    private String processDefinitionId;

    /** 流程名称 */
    private String processName;

    /** 发起数量 */
    private Long startCount;

    /** 平均处理时长(小时) */
    private BigDecimal avgProcessTime;

    /** 完成率(%) */
    private BigDecimal completionRate;

    /** 排名 */
    private Integer rank;
}
