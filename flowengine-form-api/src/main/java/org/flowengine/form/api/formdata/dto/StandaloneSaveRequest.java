package org.flowengine.form.api.formdata.dto;

import lombok.Data;

import java.util.Map;

/**
 * 20261013-chenweihua: 脱离流程的表单保存请求体（批次 B4 / F4.6）
 *
 * <p>🔴 同 {@link CrossVersionQueryRequest}：不得出现 Jackson 2 的 JsonNode。</p>
 *
 * @author chenweihua
 */
@Data
public class StandaloneSaveRequest {

    /** 表单 key，如 fd_6 */
    private String formKey;

    /** 表单版本；不传按 v1 处理 */
    private Integer formVersion;

    /** 字段值，key 为 field 名（如 Fabc123，不带 f_ 前缀） */
    private Map<String, Object> formData;

    /** true=草稿（可为空）；false=正式提交（为空会被拒绝）。不传按草稿处理 */
    private Boolean isDraft;

    /** 操作人；不传取当前登录用户 */
    private String operator;
}
