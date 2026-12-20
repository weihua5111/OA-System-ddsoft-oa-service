package org.flowengine.asset.domain.service;

import org.flowengine.asset.domain.enums.LabelReason;
import org.flowengine.common.core.exception.ServiceException;

/**
 * 标签规则。20261219-chenweihua：二维码只放资产编码短链，
 * 金额与责任人一旦被印到标签上就无法回收。
 */
public final class LabelPolicy {

    private LabelPolicy() {
    }

    public static String assertReason(String reason) {
        if (!LabelReason.isValid(reason)) {
            throw new ServiceException("[ASSET_001] 重打原因必须是 "
                    + "DAMAGE/LOST/INFO_CHANGED/FIRST_PRINT 之一");
        }
        return reason;
    }

    public static String assertLabelType(String labelType) {
        if (labelType == null || labelType.isBlank()) {
            return "QRCODE";
        }
        if (!"QRCODE".equals(labelType) && !"BARCODE".equals(labelType) && !"RFID".equals(labelType)) {
            throw new ServiceException("[ASSET_001] 标签类型非法");
        }
        return labelType;
    }

    public static void assertSinglePrimary(long activePrimaryCount) {
        if (activePrimaryCount > 1) {
            throw new ServiceException("[ASSET_008] 一张卡片只能有一张有效主标签");
        }
    }

    public static String qrPayload(String baseUrl, String assetNo) {
        if (assetNo == null || assetNo.isBlank()) {
            throw new ServiceException("[ASSET_001] 资产编码为空，无法生成标签载荷");
        }
        String prefix = baseUrl == null || baseUrl.isBlank() ? "" : baseUrl.replaceAll("/$", "");
        return prefix + "/a/" + assetNo;
    }

    public static String labelNo(String assetNo, long sequence) {
        return "LBL-" + assetNo + "-" + String.format("%04d", sequence);
    }
}
