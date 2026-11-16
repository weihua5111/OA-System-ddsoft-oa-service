package org.flowengine.dataquery.domain.value;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 一次查询的单个条件（列下标 + 用户输入值）。
 * 20261116-chenweihua：用 idx 而非列名传参，避免重名列与大小写差异带来的歧义。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QueryCondition implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 列下标（0 起），必须是配置里的查询列之一 */
    private Integer idx;

    /** 用户输入值（未归一化） */
    private String value;
}
