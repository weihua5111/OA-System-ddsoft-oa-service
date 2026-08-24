package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 饼图数据项VO
 */
@Data
public class PieChartItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 名称 */
    private String name;

    /** 数量 */
    private Integer num;
}
