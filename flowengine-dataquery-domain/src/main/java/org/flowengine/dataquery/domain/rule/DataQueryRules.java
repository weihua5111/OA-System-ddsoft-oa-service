package org.flowengine.dataquery.domain.rule;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.flowengine.dataquery.domain.value.QueryCondition;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 数据查询系统的领域规则（无状态、无 IO、可单测）。
 *
 * <p>20261116-chenweihua：所有「什么算合法配置 / 什么算命中 / 什么算过期」的判断都收在这里，
 * 应用层只做编排，Controller 只做搬运。规则集中一处的好处是：
 * 预览接口与保存接口用的是同一套校验，不会出现「预览能过、保存入库炸」的割裂。
 */
public final class DataQueryRules {

    private DataQueryRules() {
    }

    /**
     * 归一化：去首尾空格 + 转小写。
     *
     * <p>契约确认「全部命中才返回」，用户输入「 张三 」与表里的「张三」必须算同一个值；
     * 大小写同理（工号 abc123 / ABC123）。因此归一化口径只此一处，
     * 入库拼 matchKey 与查询拼 matchKey 都走它 —— 两边口径一旦分叉，查询必然查不到。
     */
    public static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 拼查询键：按查询列的配置顺序取归一化值，用不可见分隔符 \u0001 连接。
     *
     * <p>用分隔符而不是简单拼接，是为了避免「AB + C」与「A + BC」拼成同一个键。
     */
    public static String buildMatchKey(Map<String, String> vals, List<ColumnDef> queryColumns) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < queryColumns.size(); i++) {
            if (i > 0) {
                sb.append(DataQueryCodes.MATCH_KEY_SEPARATOR);
            }
            ColumnDef column = queryColumns.get(i);
            sb.append(normalize(vals.get(String.valueOf(column.getIdx()))));
        }
        return sb.toString();
    }

    /**
     * 按表头行解析列名。
     *
     * @param rows      表格全部行（0 起下标，元素为单元格文本，已 trim）
     * @param headerRow 表头行号（1 起）
     */
    public static List<ColumnDef> parseHeader(List<List<String>> rows, Integer headerRow) {
        if (headerRow == null || headerRow < 1) {
            throw new ServiceException("表头行必须是大于 0 的行号", DataQueryCodes.BAD_REQUEST);
        }
        if (rows == null || rows.size() < headerRow) {
            throw new ServiceException(
                    "表头行（第 " + headerRow + " 行）超出表格范围，表格共 " + (rows == null ? 0 : rows.size()) + " 行",
                    DataQueryCodes.BAD_REQUEST);
        }
        List<String> header = rows.get(headerRow - 1);
        List<ColumnDef> columns = new ArrayList<>();
        for (int idx = 0; idx < header.size(); idx++) {
            String name = header.get(idx) == null ? "" : header.get(idx).trim();
            if (name.isEmpty()) {
                // 空表头列既不可能是结果列也不可能是查询列，直接不收录
                continue;
            }
            columns.add(ColumnDef.of(idx, name));
        }
        if (columns.isEmpty()) {
            throw new ServiceException("表头行（第 " + headerRow + " 行）没有读到任何列名，请确认表头行设置", DataQueryCodes.BAD_REQUEST);
        }
        return columns;
    }

    /**
     * 从开始行起构建行数据。
     *
     * <p>只收「列名非空」的列（与 parseHeader 口径一致）；全空的整行跳过，
     * 否则用户会查到一个「所有条件都为空、但都命中空值」的幽灵行。
     *
     * @param rows         表格全部行
     * @param columns      表头解析出的列
     * @param startRow     数据起始行号（1 起）
     * @param queryColumns 查询列（决定 matchKey）
     */
    public static List<DataQueryRow> buildRows(List<List<String>> rows, List<ColumnDef> columns,
                                               Integer startRow, List<ColumnDef> queryColumns) {
        if (startRow == null || startRow < 1) {
            throw new ServiceException("开始行必须是大于 0 的行号", DataQueryCodes.BAD_REQUEST);
        }
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("表格没有读到任何内容", DataQueryCodes.BAD_REQUEST);
        }
        if (rows.size() < startRow) {
            throw new ServiceException(
                    "开始行（第 " + startRow + " 行）超出表格范围，表格共 " + rows.size() + " 行", DataQueryCodes.BAD_REQUEST);
        }
        int potential = rows.size() - startRow + 1;
        if (potential > DataQueryCodes.MAX_DATA_ROWS) {
            throw new ServiceException(
                    "自第 " + startRow + " 行起共 " + potential + " 行，超过上限 " + DataQueryCodes.MAX_DATA_ROWS
                            + " 行，请拆分表格后再上传", DataQueryCodes.BAD_REQUEST);
        }

        List<DataQueryRow> result = new ArrayList<>();
        for (int r = startRow - 1; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            Map<String, String> vals = new LinkedHashMap<>();
            boolean allBlank = true;
            for (ColumnDef column : columns) {
                String value = cell(row, column.getIdx());
                vals.put(String.valueOf(column.getIdx()), value);
                if (!value.isEmpty()) {
                    allBlank = false;
                }
            }
            if (allBlank) {
                continue;
            }
            String matchKey = buildMatchKey(vals, queryColumns);
            if (matchKey.length() > DataQueryCodes.MATCH_KEY_MAX_LENGTH) {
                throw new ServiceException(
                        "表格第 " + (r + 1) + " 行的查询列取值合计 " + matchKey.length()
                                + " 个字符，超过索引上限 " + DataQueryCodes.MATCH_KEY_MAX_LENGTH
                                + " 个字符；请减少查询列或缩短该行取值后重新上传",
                        DataQueryCodes.BAD_REQUEST);
            }
            result.add(new DataQueryRow()
                    .setRowNo(r + 1)
                    .setVals(vals)
                    .setMatchKey(matchKey));
        }
        if (result.isEmpty()) {
            throw new ServiceException("自第 " + startRow + " 行起没有读到任何数据", DataQueryCodes.BAD_REQUEST);
        }
        return result;
    }

    /**
     * 把前端提交的列下标解析成列定义（保留用户选择顺序、去重）。
     *
     * <p>前端只传 idx，名称/字母由后端按「已解析列」回填 —— 不信任客户端传来的列名，
     * 否则改个名字就能让查询页显示与数据无关的标题。
     */
    public static List<ColumnDef> resolveColumns(List<ColumnDef> known, List<Integer> idxList, String fieldLabel) {
        if (idxList == null || idxList.isEmpty()) {
            throw new ServiceException("请至少选择一个" + fieldLabel, DataQueryCodes.BAD_REQUEST);
        }
        Set<Integer> unique = new LinkedHashSet<>(idxList);
        List<ColumnDef> resolved = new ArrayList<>();
        for (Integer idx : unique) {
            if (idx == null) {
                continue;
            }
            boolean found = false;
            for (ColumnDef column : known) {
                if (column.getIdx() == idx) {
                    resolved.add(ColumnDef.of(column.getIdx(), column.getName()));
                    found = true;
                    break;
                }
            }
            if (!found) {
                throw new ServiceException(
                        "所选" + fieldLabel + "（" + ColumnDef.columnLetter(idx) + " 列）在表格中不存在，请重新上传表格",
                        DataQueryCodes.BAD_REQUEST);
            }
        }
        if (resolved.isEmpty()) {
            throw new ServiceException("请至少选择一个" + fieldLabel, DataQueryCodes.BAD_REQUEST);
        }
        return resolved;
    }

    /** 配置字段的基础校验（与文件解析无关的那部分） */
    public static void validateConfig(DataQueryConfig config) {
        if (isBlank(config.getSysName())) {
            throw new ServiceException("系统名称不能为空", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getSysName().trim().length() > 50) {
            throw new ServiceException("系统名称不能超过 50 个字符", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getPromptText() != null && config.getPromptText().length() > 500) {
            throw new ServiceException("提示文字不能超过 500 个字符", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getLogoUrl() != null && config.getLogoUrl().length() > 500) {
            throw new ServiceException("logo 地址过长", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getHeaderRow() == null || config.getHeaderRow() < 1) {
            throw new ServiceException("表头行必须是大于 0 的行号", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getStartRow() == null || config.getStartRow() < 1) {
            throw new ServiceException("开始行必须是大于 0 的行号", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getStartRow() <= config.getHeaderRow()) {
            throw new ServiceException("开始行必须大于表头行（表头行 " + config.getHeaderRow()
                    + "，开始行 " + config.getStartRow() + "）", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getQueryLimit() == null) {
            config.setQueryLimit(0);
        }
        if (config.getQueryLimit() < 0) {
            throw new ServiceException("查询次数不能为负数（0 表示不限）", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getResultColumns() == null || config.getResultColumns().isEmpty()) {
            throw new ServiceException("请至少选择一个结果列", DataQueryCodes.BAD_REQUEST);
        }
        if (config.getQueryColumns() == null || config.getQueryColumns().isEmpty()) {
            throw new ServiceException("请至少选择一个查询列", DataQueryCodes.BAD_REQUEST);
        }
    }

    /** 是否已过截止时间（null 视为不限） */
    public static boolean isExpired(LocalDateTime deadline, LocalDateTime now) {
        return deadline != null && now.isAfter(deadline);
    }

    /** 剩余次数：不限次数返回 null（前端显示「不限制」） */
    public static Integer remaining(Integer queryLimit, int usedCount) {
        if (queryLimit == null || queryLimit <= 0) {
            return null;
        }
        return Math.max(0, queryLimit - usedCount);
    }

    /**
     * 校验公开端提交的条件：必须覆盖全部查询列、每列都填了非空值。
     *
     * <p>「全输入对时才能显示数据」= 少填一个条件就不查。所以这里要求「全覆盖」而不是
     * 「填了哪个查哪个」，否则用户只填一个条件就能绕开其它条件拿到数据。
     */
    public static List<QueryCondition> normalizeConditions(List<ColumnDef> queryColumns, List<QueryCondition> conditions) {
        if (conditions == null || conditions.isEmpty()) {
            throw new ServiceException("请填写全部查询条件", DataQueryCodes.BAD_REQUEST);
        }
        Map<Integer, String> submitted = new LinkedHashMap<>();
        for (QueryCondition condition : conditions) {
            if (condition == null || condition.getIdx() == null) {
                continue;
            }
            submitted.put(condition.getIdx(), condition.getValue() == null ? "" : condition.getValue().trim());
        }
        List<QueryCondition> ordered = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (ColumnDef column : queryColumns) {
            String value = submitted.get(column.getIdx());
            if (value == null || value.isEmpty()) {
                missing.add(column.getName() + "(" + column.getLetter() + ")");
                continue;
            }
            ordered.add(new QueryCondition(column.getIdx(), value));
        }
        if (!missing.isEmpty()) {
            throw new ServiceException("请填写全部查询条件，缺少：" + String.join("、", missing), DataQueryCodes.BAD_REQUEST);
        }
        return ordered;
    }

    /**
     * 统计开始行起的数据行数（跳过全空行），用于预解析时告诉用户「这份表会导入多少行」。
     * 与 buildRows 的跳过规则必须一致，否则预览显示 200 行、保存后变成 197 行。
     */
    public static int countDataRows(List<List<String>> rows, List<ColumnDef> columns, Integer startRow) {
        if (rows == null || startRow == null || startRow < 1 || rows.size() < startRow) {
            return 0;
        }
        int count = 0;
        for (int r = startRow - 1; r < rows.size(); r++) {
            if (!isBlankRow(rows.get(r), columns)) {
                count++;
            }
        }
        return count;
    }

    /** 取前 limit 行非空数据的样例（按列顺序），供预览确认表头行/开始行是否设对 */
    public static List<List<String>> sampleRows(List<List<String>> rows, List<ColumnDef> columns,
                                                Integer startRow, int limit) {
        List<List<String>> samples = new ArrayList<>();
        if (rows == null || startRow == null || startRow < 1 || rows.size() < startRow) {
            return samples;
        }
        for (int r = startRow - 1; r < rows.size() && samples.size() < limit; r++) {
            List<String> source = rows.get(r);
            if (isBlankRow(source, columns)) {
                continue;
            }
            List<String> line = new ArrayList<>(columns.size());
            for (ColumnDef column : columns) {
                line.add(cell(source, column.getIdx()));
            }
            samples.add(line);
        }
        return samples;
    }

    private static boolean isBlankRow(List<String> row, List<ColumnDef> columns) {
        for (ColumnDef column : columns) {
            if (!cell(row, column.getIdx()).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static String cell(List<String> row, int idx) {
        if (row == null || idx < 0 || idx >= row.size()) {
            return "";
        }
        String value = row.get(idx);
        return value == null ? "" : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
