package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 构成拆解（契约 ComposeData）。优先级：单元 > 维度 > 因子（FR-DETAIL-04）。
 * items.value 读时按「累计 × 占比」现算，不存库。
 */
@Data
@Schema(description = "指标构成拆解")
public class IndCompose {

    /** 单元组成 / 维度组成 / 因子组成 */
    private String type;

    private String note;

    private List<IndComposeItem> items;
}