package org.flowengine.studio.application.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 事件批量提交请求（文档 34 §11.4：对象级增量）
 * <p>
 * ID 一律用 String：前端雪花只能当字符串传，避免 Long 反序列化丢精度。
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
@Data
public class StudioEventBatchRequest {

    /** 项目 ID（新增行必填） */
    private String projectId;

    /** 页面 ID */
    private String pageId;

    /** 新增或修改 */
    private List<StudioEventUpsertItem> upserts = new ArrayList<>();

    /** 软删 ID 列表（字符串雪花） */
    private List<String> deleteIds = new ArrayList<>();

    @Data
    public static class StudioEventUpsertItem {
        /** 已有行雪花 ID；空=新增 */
        private String id;
        /** 前端临时 ID，新增时原样回写 */
        private String tempId;
        /** 组件节点；页面事件传 "" 或 null */
        private String nodeId;
        /** page / component */
        private String scope;
        private String trigger;
        private String triggerParam;
        /** 动作链 JSON */
        private String actions;
        private Integer sortNo;
        /** 1/0，缺省 1 */
        private String enabled;
        /** 更新必填；新增忽略 */
        private Integer revision;
    }
}
