package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 趋势数据VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TrendVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 时间维度: 日期/周/月 */
    private String date;

    /** 数量 */
    private Long count;

    /** 数值 */
    private BigDecimal value;

    /** 环比增长率(%) */
    private BigDecimal chainRate;

    /** 同比增长率(%) */
    private BigDecimal yearOnYearRate;
}
