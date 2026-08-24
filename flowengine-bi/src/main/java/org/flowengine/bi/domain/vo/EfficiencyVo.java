package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 效率分析VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class EfficiencyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 平均处理时长(小时) */
    private BigDecimal avgProcessTime;

    /** 最快处理时长(小时) */
    private BigDecimal minProcessTime;

    /** 最慢处理时长(小时) */
    private BigDecimal maxProcessTime;

    /** 按时完成率(%) */
    private BigDecimal onTimeRate;

    /** 超时率(%) */
    private BigDecimal overtimeRate;

    /** 退回率(%) */
    private BigDecimal returnRate;
}
