package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 血缘节点（契约 LineageNode）。节点 id（SYS-xxx/IND-xxx）跨指标共享，
 * 存储按 (indicator_id, id) 各存一行，读取时只取本指标的图。
 */
@Data
@Schema(description = "血缘节点")
public class IndLineageNode {

    private String id;

    private String name;

    /** 系统/表/字段/指标/看板/订阅/报告/API */
    private String kind;

    private int level;
}