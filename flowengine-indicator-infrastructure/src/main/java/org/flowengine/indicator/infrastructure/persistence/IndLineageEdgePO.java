package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 血缘边持久化对象（ind_lineage_edge）。内部行 bigint 雪花主键，按 id 升序即插入序。
 */
@Data
@Accessors(chain = true)
@TableName("ind_lineage_edge")
public class IndLineageEdgePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String indicatorId;

    private String fromId;

    private String toId;

    private String rel;

    private String label;

    private String tenantId;
}