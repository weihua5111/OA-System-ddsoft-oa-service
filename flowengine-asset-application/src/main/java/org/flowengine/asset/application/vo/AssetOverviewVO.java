package org.flowengine.asset.application.vo;

import lombok.Data;

import java.util.List;

@Data
public class AssetOverviewVO {
    private AssetDetailVO card;
    private List<AssetEventVO> events;
    private List<BillVO> bills = List.of();
    private List<DepreciationVO> depreciations = List.of();
    /** 工单表与盘点三表尚未建（批次 2），故为空 */
    private List<?> workOrders = List.of();
    private List<?> inventories = List.of();
}
