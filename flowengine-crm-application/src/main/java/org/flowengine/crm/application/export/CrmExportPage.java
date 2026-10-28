package org.flowengine.crm.application.export;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Collections;
import java.util.List;

/**
 * 导出取数的一批结果。
 *
 * <p>20261026-chenweihua：带出总条数是为了算进度 ——
 * 不知道一共要导多少行，进度条就只能瞎猜（要么卡在 0% 要么直接跳到 100%）。
 */
@Data
@Accessors(chain = true)
public class CrmExportPage {

    /** 本批数据行 */
    private List<?> rows;

    /** 当前筛选条件下的总条数（该模块仓储分页返回的 total） */
    private long total;

    public static CrmExportPage of(List<?> rows, long total) {
        CrmExportPage page = new CrmExportPage();
        page.setRows(rows == null ? Collections.emptyList() : rows);
        page.setTotal(total);
        return page;
    }
}
