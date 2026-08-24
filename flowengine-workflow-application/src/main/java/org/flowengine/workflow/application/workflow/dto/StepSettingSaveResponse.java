package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 批量保存步骤配置的响应（POST /workflow/step/setting/save）。
 *
 * <p>服务端在事务提交后计算新的 modelEtag，前端用它作为下次保存的 {@code If-Match}。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "批量保存步骤配置响应")
public class StepSettingSaveResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "本次成功保存的 stepId 列表")
    private List<String> savedStepIds;

    @Schema(description = "本次保存后 model 维度的最新 updateTime（毫秒）")
    private Long latestUpdatedAt;

    /**
     * 新 etag —— 用于下次保存的 If-Match 头。
     * <p>算法：服务端基于"已持久化的 PO"重新计算（见 {@code StepSettingQueryApplicationService#buildEtag}）。
     */
    @Schema(description = "新 etag（用于下次保存的 If-Match 头）")
    private String newEtag;
}