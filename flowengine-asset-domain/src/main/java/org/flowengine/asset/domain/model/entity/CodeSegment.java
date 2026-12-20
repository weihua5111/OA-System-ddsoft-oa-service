package org.flowengine.asset.domain.model.entity;

import lombok.Data;

/**
 * 编码段。与 JSON 字段名逐字一致，Jackson 直接反序列化，不额外做 DTO 转换。
 */
@Data
public class CodeSegment {

    private String type;
    private String value;
    private Integer width;
    private String resetScope;
    private Integer start;
}
