package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目统计百分比VO
 */
@Data
public class ProjectPercentVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 状态名称 */
    private String name;

    /** 数量 */
    private Integer count;

    /** 百分比 */
    private Double percent;
}
