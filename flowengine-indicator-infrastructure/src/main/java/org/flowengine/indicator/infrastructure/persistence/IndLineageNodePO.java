package org.flowengine.indicator.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261115-chenweihua
 * 血缘节点持久化对象（ind_lineage_node）。复合主键 (indicator_id, id)：
 * 节点 id 跨指标共享，每个指标的图各存一份；@TableId 标 id 仅供 MP 识别，
 * 查询一律带 indicator_id 条件，不做单 id 的 selectById。
 */
@Data
@Accessors(chain = true)
@TableName("ind_lineage_node")
public class IndLineageNodePO {

    @TableId(type = IdType.INPUT)
    private String id;

    private String indicatorId;

    private String name;

    private String kind;

    private Integer level;

    private String tenantId;
}