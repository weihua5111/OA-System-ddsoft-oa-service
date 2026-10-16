package org.flowengine.workflow.application.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 更新流程模型DTO
 * <p>
 * 业务表单字段全部继承自 {@link ModelBusinessFields}（唯一事实来源），
 * 本类只声明「模型本体字段」——{@code modelEditorJson} / {@code formJson} /
 * {@code formType} 由 BPMN 编辑器等其它链路维护，业务弹窗不提交它们，
 * 因此更新时必须保持「传了才改、没传不动」的语义，绝不能被 null 覆盖。
 *
 * @author chenweihua
 * @since 2026-10-15
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "更新流程模型")
@JsonIgnoreProperties(ignoreUnknown = true)
public class ModelUpdateDTO extends ModelBusinessFields {

    @Schema(description = "模型编辑器JSON")
    private String modelEditorJson;

    @Schema(description = "表单JSON")
    private String formJson;

    @Schema(description = "表单类型")
    private String formType;
}
