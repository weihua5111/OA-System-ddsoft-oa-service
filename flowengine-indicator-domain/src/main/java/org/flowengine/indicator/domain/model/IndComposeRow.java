package org.flowengine.indicator.domain.model;

import lombok.Data;

/**
 * 20261115-chenweihua
 * 构成存储行（ind_compose 一行 = 一个构成项）。应用层按 composeType 分组装配 IndCompose，
 * ratio 存小数（0.12），输出时 ×100。
 */
@Data
public class IndComposeRow {

    private String composeType;

    private String note;

    private String itemName;

    private double ratio;

    private int sortNo;
}