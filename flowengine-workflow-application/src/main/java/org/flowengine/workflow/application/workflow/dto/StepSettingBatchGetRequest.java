package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量加载步骤配置的请求体（POST /workflow/step/setting/batch-get）。
 *
 * <p>设计取舍：
 * <ul>
 *   <li>使用 POST 而非 GET：URL 长度限制 + 复杂查询参数用 body 更直观</li>
 *   <li>{@code stepIds} 可空：空 = "加载该 model 全部 step 配置"（首次进入编辑器）</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
@Schema(description = "批量加载步骤配置请求")
public class StepSettingBatchGetRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotBlank(message = "modelId 不能为空")
    @Schema(description = "流程模型 ID（数字字符串或 modelKey）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String modelId;

    @Schema(description = "BPMN 节点 ID 列表；空或 null 表示加载该 model 全部 step 配置")
    private List<String> stepIds;

    /** 20260805-新增：指定版本号获取配置（为空则按 modelId 模糊匹配） */
    @Schema(description = "流程版本号；为空则按 modelId 模糊匹配所有版本")
    private Integer procVersion;
}