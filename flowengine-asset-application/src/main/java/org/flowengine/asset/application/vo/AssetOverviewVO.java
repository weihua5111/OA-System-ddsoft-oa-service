package org.flowengine.asset.application.vo;

import lombok.Data;

import java.util.List;

@Data
public class AssetOverviewVO {
    private AssetDetailVO card;
    private List<AssetEventVO> events;
    /** M2+ 占位：单据、折旧、工单、盘点在 M1 固定为空数组 */
    private List<?> bills = List.of();
    private List<?> depreciations = List.of();
    private List<?> workOrders = List.of();
    private List<?> inventories = List.of();
}
