package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 柱状图数据项VO
 */
@Data
public class HistogramItemVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 名称 */
    private String name;

    /** 月份 */
    private String month;

    /** 数量 */
    private Integer count;
}
