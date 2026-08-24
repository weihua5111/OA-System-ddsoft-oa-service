package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 待办统计VO
 */
@Data
public class TodoStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 待办数量 */
    private Integer daiBanCount;

    /** 在办数量 */
    private Integer zaiBanCount;

    /** 待阅数量 */
    private Integer daiYueCount;

    /** 已办数量 */
    private Integer yiBanCount;

    /** 本月新增 */
    private Integer monthAdd;

    /** 正常数量 */
    private Integer normalCount;

    /** 预警数量 */
    private Integer earlyWarningCount;

    /** 超时数量 */
    private Integer timeoutCount;

    /** 办结率 */
    private Integer completionRate;
}
