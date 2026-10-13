package org.flowengine.form.api.formdata.dto;

import lombok.Data;

/**
 * 20261013-chenweihua: 字段关联映射请求体（批次 B5 / F5.4）
 *
 * <p>🔴 同 {@link CrossVersionQueryRequest}：Boot 4 的 {@code @RequestBody} 用 Jackson 3，
 * DTO 里不得出现 Jackson 2 的 JsonNode，否则抛 {@code InvalidDefinitionException}。</p>
 *
 * @author chenweihua
 */
@Data
public class FieldRenameRequest {

    /** 表单 key */
    private String formKey;

    /** 新组件的 field 名 */
    private String newField;

    /** 关联到的历史退役 field 名 */
    private String oldField;

    /** 历史字段所在版本；不传由后端从元数据反查 */
    private Integer oldVersion;
}
