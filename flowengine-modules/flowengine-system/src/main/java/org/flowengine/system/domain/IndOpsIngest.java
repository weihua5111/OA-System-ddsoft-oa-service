package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/** 指标采集任务映射，供重触发与状态留痕。 */
@Data
@TableName("ind_ops_ingest")
public class IndOpsIngest implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String system;
    private Integer indicators;
    private Integer direct;
    private BigDecimal rate;
    private String freq;
    private String status;
    private Integer sortNo;
    private String tenantId;
}
