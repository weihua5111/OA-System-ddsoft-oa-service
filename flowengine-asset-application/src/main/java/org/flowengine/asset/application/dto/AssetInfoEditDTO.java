package org.flowengine.asset.application.dto;

import java.math.BigDecimal;

/**
 * 台账可编辑字段。20261219-chenweihua：只列非关键字段，
 * 出现本 record 之外的字段名由 JSON 反序列化忽略，天然没有关键字段通道。
 */
public record AssetInfoEditDTO(String assetName, String serialNo, String rfidNo, String externalSystem,
                               String externalNo, String brandId, String model, String unit, String extJson,
                               String remark, String warrantyTerms, String meterValue, String meterUnit,
                               String mainImageFileId, Integer revision) {

    public BigDecimal meterValueAmount() {
        return meterValue == null || meterValue.isBlank() ? null : new BigDecimal(meterValue);
    }

    public Long mainImageFileIdValue() {
        return mainImageFileId == null || mainImageFileId.isBlank() ? null : Long.valueOf(mainImageFileId);
    }
}
