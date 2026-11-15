package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 采集接入情况持久化对象（ind_ops_ingest）。
 */
@Data
@Accessors(chain = true)
@TableName("ind_ops_ingest")
public class IndOpsIngestPO {

    @TableId(type = IdType.ASSIGN_ID)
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
