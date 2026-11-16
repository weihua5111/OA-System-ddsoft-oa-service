package org.flowengine.dataquery.application.dto;

import org.flowengine.dataquery.domain.value.ColumnDef;

import java.io.Serializable;

/**
 * 列定义出参（idx / 名称 / 列字母）。
 * 20261116-chenweihua：前端按 idx 提交条件与渲染列，name/letter 只用于显示。
 */
public record ColumnVO(int idx, String name, String letter) implements Serializable {

    public static ColumnVO from(ColumnDef column) {
        return new ColumnVO(column.getIdx(), column.getName(), column.getLetter());
    }
}
