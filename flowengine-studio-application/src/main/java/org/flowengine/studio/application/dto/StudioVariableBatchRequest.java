package org.flowengine.studio.application.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 变量批量提交请求（文档 34 §11.4）
 * <p>
 * ID 一律 String，口径同 {@link StudioEventBatchRequest}。
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@Data
public class StudioVariableBatchRequest {

    private String projectId;

    /**
     * 页面变量所属页；仅当 upserts 含 page 作用域时必填。
     * 全局变量可空。
     */
    private String pageId;

    private List<StudioVariableUpsertItem> upserts = new ArrayList<>();

    private List<String> deleteIds = new ArrayList<>();

    @Data
    public static class StudioVariableUpsertItem {
        private String id;
        private String tempId;
        /** global / page */
        private String scope;
        private String name;
        private String value;
        /** text|number|boolean|color */
        private String valueType;
        private Integer sortNo;
        private Integer revision;
    }
}
