package org.flowengine.crm.domain.report;

import lombok.Data;

/**
 * 通用报表的一列定义。
 *
 * <p>20261030-chenweihua：列的 key 与 title 必须与前端定义表
 * （{@code src/views/crms/stat/report/registry.ts}）逐字一致 ——
 * 前端表格是按 key 取值渲染的，对不上就是整列空白。
 */
@Data
public class CrmReportColumn {

    /** 列字段 key（驼峰，与前端定义表一致） */
    private String key;

    /** 列标题 */
    private String title;

    /** 是否数值列（数值列右对齐并带千分位） */
    private boolean numeric;

    public CrmReportColumn() {
    }

    public CrmReportColumn(String key, String title, boolean numeric) {
        this.key = key;
        this.title = title;
        this.numeric = numeric;
    }
}
