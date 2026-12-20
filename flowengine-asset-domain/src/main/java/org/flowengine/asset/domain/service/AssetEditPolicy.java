package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 台账关键字段黑名单。20261219-chenweihua：这些字段只能由单据（M2）修改，
 * 直接在 M1 放开会让状态与价值口径在两条链路同时可写，无法追溯。
 */
public final class AssetEditPolicy {

    /** 批量修改的单次上限：一次请求 1000 条已在内存与事务时长之间取平衡 */
    public static final int MAX_BATCH_SIZE = 1000;

    private static final Set<String> CRITICAL_FIELDS = Set.of(
            "category_id", "dept_id", "owner_user_id", "user_id", "keeper_user_id",
            "cost_center", "location_id", "status", "use_status", "quantity",
            "original_value", "useful_life", "salvage_rate", "depreciation_method",
            "is_fixed_asset", "book_id", "impairment");

    private AssetEditPolicy() {
    }

    /** 入参是 DTO 中非 null 的驼峰字段名集合，转换为下划线后与黑名单比对 */
    public static void assertNoCriticalField(Set<String> presentFields) {
        if (presentFields == null) {
            return;
        }
        for (String field : presentFields) {
            if (field == null) {
                continue;
            }
            String snake = field.replaceAll("([A-Z])", "_$1").toLowerCase();
            if (CRITICAL_FIELDS.contains(snake)) {
                throw new ServiceException("[ASSET_008] 关键字段【" + field + "】必须走变更单（M2）");
            }
        }
    }

    public static void assertBatchSize(int size) {
        if (size < 1 || size > MAX_BATCH_SIZE) {
            throw new ServiceException("[ASSET_001] 批量修改条数必须在 1~" + MAX_BATCH_SIZE + " 之间");
        }
    }

    public static Set<String> editableFieldNames() {
        return new LinkedHashSet<>(Set.of(
                "assetName", "serialNo", "rfidNo", "externalSystem", "externalNo",
                "brandId", "model", "unit", "extJson", "remark", "warrantyTerms",
                "meterValue", "meterUnit", "mainImageFileId", "revision"));
    }
}
