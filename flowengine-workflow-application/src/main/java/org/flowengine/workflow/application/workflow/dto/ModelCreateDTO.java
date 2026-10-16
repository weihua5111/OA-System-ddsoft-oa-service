package org.flowengine.workflow.application.workflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSetter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 创建流程模型DTO
 * <p>
 * 业务表单字段全部继承自 {@link ModelBusinessFields}（唯一事实来源），
 * 本类只声明「模型本体字段」——它们由 BPMN 编辑器等其它链路维护，
 * 不属于新建业务弹窗的提交范围。
 *
 * @author chenweihua
 * @since 2026-10-15
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "创建流程模型")
@JsonIgnoreProperties(ignoreUnknown = true)
public class ModelCreateDTO extends ModelBusinessFields {

    @Schema(description = "模型Key")
    private String modelKey;

    @Schema(description = "模型编辑器JSON")
    private String modelEditorJson;

    @Schema(description = "表单JSON")
    private String formJson;

    @Schema(description = "表单类型")
    private String formType;

    // 兼容前端字段名：前端旧调用方传 name / key
    @JsonSetter("name")
    public void setName(String name) {
        this.setModelName(name);
    }

    @JsonSetter("key")
    public void setKey(String key) {
        this.setModelKey(key);
    }
}
