package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

public record CategorySaveDTO(String id, String categoryCode, String categoryName, String parentId,
                              String gbCode, String defaultDepreciationMethod, Integer defaultUsefulLife,
                              String defaultSalvageRate, String codePrefix, String isFixedAsset,
                              String isItAsset, Integer sortOrder, String remark, Integer revision) {

    public BigDecimal salvageRateValue() {
        return defaultSalvageRate == null || defaultSalvageRate.isBlank() ? null : new BigDecimal(defaultSalvageRate);
    }
}
