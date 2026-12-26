package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** OKR 关键结果映射，供评分建议的确定性计算。 */
@Data
@TableName("fe_okr_key_result")
public class FeOkrKeyResult implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long objectiveId;
    private Long cycleId;
    private String krNo;
    private String title;
    private String description;
    private String metricType;
    private String krType;
    private String direction;
    private String unit;
    private BigDecimal startValue;
    private BigDecimal targetValue;
    private BigDecimal currentValue;
    private Long ownerId;
    private Long deptId;
    private BigDecimal weight;
    private String confidence;
    private Integer progress;
    private BigDecimal score;
    private String status;
    private Integer sortOrder;
    private String delFlag;
    private String tenantId;
    private Integer version;
}
