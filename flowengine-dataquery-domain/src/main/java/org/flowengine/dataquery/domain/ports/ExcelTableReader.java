package org.flowengine.dataquery.domain.ports;

import java.io.InputStream;
import java.util.List;

/**
 * 表格读取端口：把上传文件读成「行 × 列」的纯文本矩阵。
 *
 * <p>20261116-chenweihua：领域层只认矩阵，不认 Excel 库 ——
 * 换 fast-excel / POI / 纯文本 CSV 都不影响「表头行 / 开始行 / matchKey」的规则。
 * 实现必须保证：数字单元格按原始精度输出（不能让手机号变成 1.380001E10）、
 * 空单元格输出空串、行内列数补齐到该表最大列数。
 */
public interface ExcelTableReader {

    /**
     * @param in       文件流（调用方负责关闭）
     * @param fileName 原始文件名，用于判断格式（xlsx/xls/csv）
     * @return 全部行，下标 0 对应表格第 1 行，单元格已 trim
     */
    List<List<String>> readAllRows(InputStream in, String fileName);
}
