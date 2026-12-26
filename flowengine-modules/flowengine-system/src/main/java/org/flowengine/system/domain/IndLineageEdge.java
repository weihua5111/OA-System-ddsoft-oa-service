package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 指标血缘边映射，供上下游溯源与异常归因。 */
@Data
@TableName("ind_lineage_edge")
public class IndLineageEdge implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;
    private String fromId;
    private String toId;
    private String rel;
    private String label;
    private String tenantId;
}
