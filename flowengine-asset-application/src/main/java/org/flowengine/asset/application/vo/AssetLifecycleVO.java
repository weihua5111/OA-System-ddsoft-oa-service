package org.flowengine.asset.application.vo;

import lombok.Data;

import java.util.List;

/** 资产履历快照；前端浏览器打印 PDF 用，后端只返回数据。 */
@Data
public class AssetLifecycleVO {
    private AssetDetailVO card;
    private List<AssetEventVO> events;
    private List<BillVO> bills;
    private List<DepreciationVO> depreciations;
}
