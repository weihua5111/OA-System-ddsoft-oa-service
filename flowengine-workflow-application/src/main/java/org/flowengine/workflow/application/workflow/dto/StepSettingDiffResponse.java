package org.flowengine.workflow.application.workflow.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 步骤配置 diff 响应（GET /workflow/step/setting/diff）。
 *
 * <p>用于：客户端保存时 etag 不匹配，弹"合并"对话框，用户三选一（保留我的 / 用服务端 / 合并）。
 * 服务端只给出"哪些字段变化了"，具体合并策略前端实现。
 *
 * <p>算法：
 * <ul>
 *   <li>服务端读当前 step 配置 → 序列化为 serverJson</li>
 *   <li>前端把自己保存时的最后已知状态序列化为 clientJson</li>
 *   <li>逐字段比对，差异字段进入 patches</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "步骤配置 diff 响应")
public class StepSettingDiffResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "服务端当前 etag")
    private String serverEtag;

    @Schema(description = "客户端传来 etag（用于前端调试展示）")
    private String clientEtag;

    @Schema(description = "字段差异列表：[{ path, oldValue, newValue }]")
    private List<FieldPatch> patches;

    /**
     * 单字段差异。前端按 {@code path} 做字段级合并提示。
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "单字段差异")
    public static class FieldPatch implements Serializable {

        private static final long serialVersionUID = 1L;

        @Schema(description = "字段路径（如 /opinionName 或 /userConfig/sponsorList）")
        private String path;

        @Schema(description = "客户端旧值（NULLNode 表示客户端未设置）")
        private JsonNode oldValue;

        @Schema(description = "服务端当前值（NULLNode 表示服务端未设置）")
        private JsonNode newValue;
    }
}