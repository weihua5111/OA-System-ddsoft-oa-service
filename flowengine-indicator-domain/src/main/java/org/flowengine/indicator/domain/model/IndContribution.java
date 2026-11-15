package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 20261115-chenweihua
 * 贡献度分解行（契约 ContributionRow）。比率类指标跨维度不可加，
 * 界面标注「按偏离量分解」，算法不区分类型。
 */
@Data
@Schema(description = "贡献度分解行")
public class IndContribution {

    private String name;

    private double value;

    /** 对总偏离的贡献量 */
    private double contribution;

    /** 占总偏离比重 % */
    private double share;

    private String level;
}