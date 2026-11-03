package org.flowengine.crm.domain.imports;

import java.util.List;

/**
 * Excel 读取端口（BP-06）。
 *
 * <p>20261102-chenweihua：Excel 是**文件格式**，是技术细节 ——
 * 领域层不该知道 xls 是什么，接口层也不该直接依赖解析库。
 * 所以这里只留一个端口：读进来的是什么格式由基础设施决定，
 * 领域与接口层只看到「表头 + 一堆行」。
 *
 * <p>实现在 infrastructure 侧（fastexcel）。
 */
public interface CrmExcelReaderPort {

    /**
     * 读 Excel 的第一个工作表。
     *
     * @param inputStream 输入流（调用方负责关闭）
     * @return 表头与数据行
     */
    CrmExcelTable read(java.io.InputStream inputStream);

    /**
     * 读出来的表格。
     *
     * @param header 表头（顺序即列顺序）
     * @param rows   数据行（每行长度与表头一致）
     */
    record CrmExcelTable(List<String> header, List<List<String>> rows) {
    }
}
