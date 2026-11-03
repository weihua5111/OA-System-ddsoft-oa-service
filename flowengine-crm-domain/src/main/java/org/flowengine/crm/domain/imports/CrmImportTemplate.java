package org.flowengine.crm.domain.imports;

import java.util.List;
import java.util.Map;

/**
 * 导入模板（BP-06）。
 *
 * <p>20261102-chenweihua：一次导入要回答四个问题 ——
 * <b>①</b> 文件的表头长什么样（决定用户下载的模板、以及解析时怎么认列）；
 * <b>②</b> 每一列落到哪个业务字段（决定怎么组装成业务对象）；
 * <b>③</b> 哪些列必填、格式怎么校验（决定「异常提示」里写什么）；
 * <b>④</b> 校验通过的行怎么落库（决定往哪张表插）。
 *
 * <p>把这四件事放在**同一个接口**里，是因为它们必须成对一致 ——
 * 表头叫「客户名称」而校验规则查「customerName」，或者
 * 校验放行了一行但入库时不认识这个字段，都会变成
 * 「预览看着都对，点入库就少一半」。
 *
 * <p><b>领域层不碰 Excel 库</b>：本接口只描述「表头 ↔ 字段」的关系，
 * 文件怎么读是基础设施的事（规范 R1/R3）。
 *
 * <p><b>列顺序即模板顺序</b>：{@link #columns()} 返回的顺序就是
 * 用户下载的模板里表头的顺序，也是预览表格的列顺序。
 */
public interface CrmImportTemplate {

    /** 模板键：与导入记录的 template_key 一致 */
    String templateKey();

    /** 模板显示名（页面与错误提示里用） */
    String templateName();

    /** 模板表头与列定义，顺序即模板顺序 */
    List<CrmImportColumn> columns();

    /**
     * 本模块的导入规则提示（给向导的「特别提示」区显示）。
     *
     * <p>20261102-chenweihua：判重口径**每个模块不一样** ——
     * 客户按「客户名称」判重，联系人按「手机号」判重（同名不同人太常见），
     * 线索按「线索名称」判重。提示文案由后端给，前端不按模块硬编码，
     * 否则加一个模块就要改前端一处文案（迟早漏）。
     *
     * @return 规则提示列表；没有特殊规则时返回空列表
     */
    default List<String> tips() {
        return List.of();
    }

    /**
     * 校验一行。
     *
     * @param row    行号（从 1 开始，与 Excel 里看到的行号一致）
     * @param values 按 {@link #columns()} 顺序解析出来的值（已 trim，null 表示空）
     * @return 错误列表，空列表表示这行通过
     */
    List<CrmImportError> validate(int row, List<String> values);

    /**
     * 校验通过的行入库。
     *
     * @param row    行号
     * @param values 按 {@link #columns()} 顺序解析出来的值
     * @return 入库结果（成功/失败 + 原因）
     */
    CrmImportRowResult persist(int row, List<String> values);

    /**
     * 解析一行。
     *
     * <p>默认实现是「按列顺序取值」，各模块若有特殊解析（日期格式、字典码值）
     * 自行覆盖。
     *
     * @param header   表头列表
     * @param rawCells 原始单元格列表
     * @return 按 {@link #columns()} 顺序的值列表；表头缺列时对应位置为 null
     */
    default List<String> parseRow(List<String> header, List<String> rawCells) {
        List<CrmImportColumn> columns = columns();
        List<String> values = new java.util.ArrayList<>(columns.size());
        for (CrmImportColumn column : columns()) {
            int index = indexOfHeader(header, column.header());
            String value = index >= 0 && index < rawCells.size() ? rawCells.get(index) : null;
            values.add(value == null ? null : value.trim());
        }
        return values;
    }

    /** 表头里某列的下标，找不到返回 -1 */
    default int indexOfHeader(List<String> header, String name) {
        if (header == null) {
            return -1;
        }
        for (int i = 0; i < header.size(); i++) {
            String cell = header.get(i);
            if (cell != null && cell.trim().equals(name)) {
                return i;
            }
        }
        return -1;
    }

    /** 模板表头列表 */
    default List<String> headers() {
        return columns().stream().map(CrmImportColumn::header).toList();
    }

    /** 模板描述成「表头 → 业务字段」的映射，给前端预览与调试用 */
    default Map<String, String> columnMapping() {
        Map<String, String> mapping = new java.util.LinkedHashMap<>();
        for (CrmImportColumn column : columns()) {
            mapping.put(column.header(), column.field());
        }
        return mapping;
    }
}
