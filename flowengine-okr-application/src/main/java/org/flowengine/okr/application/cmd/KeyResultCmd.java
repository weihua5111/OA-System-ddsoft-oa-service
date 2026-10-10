package org.flowengine.okr.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 关键结果创建/更新入参。
 * 20261010-chenweihua：刻意不含 currentValue / progress —— 它们只能由打卡链路写入，
 * 让入参对象里根本不存在这两个字段，比在服务层写 if 拒绝更可靠。
 */
@Data
public class KeyResultCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long objectiveId;

    private String title;

    private String description;

    /** numeric / percent / milestone / boolean */
    private String metricType;

    /** committed / aspirational */
    private String krType;

    /** increase / decrease / maintain */
    private String direction;

    private String unit;

    private BigDecimal startValue;

    private BigDecimal targetValue;

    private Long ownerId;

    private Long deptId;

    private BigDecimal weight;

    private Integer sortOrder;
}
