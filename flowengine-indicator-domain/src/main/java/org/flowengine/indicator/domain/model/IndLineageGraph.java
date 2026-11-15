package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 血缘图（契约 LineageGraph）：来源（系统→表→字段→指标）/衍生（指标→指标）/消费（指标→消费端）。
 */
@Data
@Schema(description = "血缘图")
public class IndLineageGraph {

    private List<IndLineageNode> nodes;

    private List<IndLineageEdge> edges;
}