package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.workflow.application.workflow.vo.StepSettingVO;

import java.io.Serializable;
import java.util.List;

/**
 * 批量加载步骤配置的响应体（POST /workflow/step/setting/batch-get）。
 *
 * <p>{@code emptyStepIds} 用于前端对"未配置 step"展示提示，不是错误：
 * <ul>
 *   <li>BPMN 节点存在但未保存任何配置 → 提示用户"该 step 还未配置，请先在配置 Tab 编辑"</li>
 *   <li>本字段不影响 HTTP 状态码（始终 200）</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "批量加载步骤配置响应")
public class StepSettingBatchGetResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "已配置的步骤列表")
    private List<StepSettingVO> items;

    @Schema(description = "BPMN 节点存在但未配置的 stepId 列表（前端可据此显示占位提示）")
    private List<String> emptyStepIds;

    @Schema(description = "本批数据中最大的 updateTime（毫秒）—— 等同 lastUpdated，供前端校验轮询基准")
    private Long latestUpdatedAt;
}