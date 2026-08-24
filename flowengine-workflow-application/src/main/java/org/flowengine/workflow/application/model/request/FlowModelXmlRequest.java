package org.flowengine.workflow.application.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 保存模型XML请求
 * <p>
 * 20260730-best practice：新增 rev 乐观锁字段。
 * 前端从 getById() 拿到当前 rev，每次 saveXml 必须带回来；
 * 后端 WHERE id=? AND rev=? 校验，0 rows → 409 Conflict。
 */
@Data
@Schema(description = "保存模型XML请求")
public class FlowModelXmlRequest {

    @NotBlank(message = "XML内容不能为空")
    @Schema(description = "BPMN XML内容")
    private String xml;

    @Schema(description = "SVG图形XML")
    private String svgXml;

    /**
     * 乐观锁版本号：客户端必须带上打开/拉取时服务端的 rev。
     * null → 走兼容路径（旧客户端）；不为 null → 走 updateBpmnXmlWithRev 乐观锁路径。
     */
    @Schema(description = "乐观锁版本号（必填；前端从 getById 返回的 rev 字段透传）")
    private Integer rev;

    /**
     * 操作人（用于 audit；可由后端从 SecurityContext 自动填充，
     * 但 request 显式带过来便于异步/批处理场景）。
     */
    @Schema(description = "更新人 userId 或 username（可选）")
    private String updateBy;
}
