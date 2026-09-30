package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.io.FileUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeExcelCellPositionMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeExcelSubtableMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelCellPositionPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelSubtablePO;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 20260401-Excel数据处理服务
 * 实现：Excel数据选择器、数据读取、导出功能
 */
@Slf4j
@Service
public class FeExcelService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HHmmss");

    private final FeExcelCellPositionMapper cellPositionMapper;
    private final FeExcelSubtableMapper subtableMapper;

    public FeExcelService(FeExcelCellPositionMapper cellPositionMapper,
                         FeExcelSubtableMapper subtableMapper) {
        this.cellPositionMapper = cellPositionMapper;
        this.subtableMapper = subtableMapper;
    }

    // ==================== Excel数据读取 ====================

    /**
     * 20260401-读取Excel文件数据
     */
    public ExcelDataResult readExcelData(String filePath, int sheetIndex, int startRow, int endRow) {
        var result = new ExcelDataResult();
        
        if (filePath == null || !Files.exists(Paths.get(filePath))) {
            result.success = false;
            result.message = "文件不存在";
            return result;
        }

        String suffix = FileUtil.extName(filePath).toLowerCase();
        if (!suffix.equals("xls") && !suffix.equals("xlsx")) {
            result.success = false;
            result.message = "不支持的文件格式";
            return result;
        }

        try (InputStream is = Files.newInputStream(Paths.get(filePath));
             Workbook workbook = WorkbookFactory.create(is)) {
            
            Sheet sheet = workbook.getSheetAt(sheetIndex);
            int lastRow = sheet.getLastRowNum();
            if (endRow == -1 || endRow > lastRow) {
                endRow = lastRow;
            }

            List<String> headers = new ArrayList<>();
            List<List<Object>> rows = new ArrayList<>();

            Row headerRow = sheet.getRow(startRow);
            if (headerRow != null) {
                for (Cell cell : headerRow) {
                    headers.add(getCellValue(cell));
                }
            }

            for (int i = startRow + 1; i <= endRow; i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                List<Object> rowData = new ArrayList<>();
                for (Cell cell : row) {
                    rowData.add(getCellValue(cell));
                }
                if (!rowData.isEmpty()) {
                    rows.add(rowData);
                }
            }

            result.success = true;
            result.headers = headers;
            result.rows = rows;
            result.totalRows = rows.size();
            result.message = "读取成功";

        } catch (IOException e) {
            log.error("读取Excel失败: filePath={}", filePath, e);
            result.success = false;
            result.message = "读取失败: " + e.getMessage();
        }

        return result;
    }

    /**
     * 20260401-读取Excel子表数据
     */
    public ExcelDataResult readSubTableExcelData(String filePath, String sheetName) {
        var result = new ExcelDataResult();
        
        if (filePath == null || !Files.exists(Paths.get(filePath))) {
            result.success = false;
            result.message = "文件不存在";
            return result;
        }

        try (InputStream is = Files.newInputStream(Paths.get(filePath));
             Workbook workbook = WorkbookFactory.create(is)) {
            
            Sheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) {
                result.success = false;
                result.message = "工作表不存在: " + sheetName;
                return result;
            }

            List<String> headers = new ArrayList<>();
            List<List<Object>> rows = new ArrayList<>();

            Row headerRow = sheet.getRow(0);
            if (headerRow != null) {
                for (Cell cell : headerRow) {
                    headers.add(getCellValue(cell));
                }
            }

            int lastRow = sheet.getLastRowNum();
            for (int i = 1; i <= lastRow; i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                
                List<Object> rowData = new ArrayList<>();
                for (Cell cell : row) {
                    rowData.add(getCellValue(cell));
                }
                if (!rowData.isEmpty()) {
                    rows.add(rowData);
                }
            }

            result.success = true;
            result.headers = headers;
            result.rows = rows;
            result.totalRows = rows.size();
            result.message = "读取成功";

        } catch (IOException e) {
            log.error("读取子表失败: filePath={}, sheetName={}", filePath, sheetName, e);
            result.success = false;
            result.message = "读取失败: " + e.getMessage();
        }

        return result;
    }

    /**
     * 20260401-获取Excel工作表列表
     */
    public List<String> getSheetNames(String filePath) {
        List<String> sheets = new ArrayList<>();
        
        if (filePath == null || !Files.exists(Paths.get(filePath))) {
            return sheets;
        }

        try (InputStream is = Files.newInputStream(Paths.get(filePath));
             Workbook workbook = WorkbookFactory.create(is)) {
            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                sheets.add(workbook.getSheetAt(i).getSheetName());
            }
        } catch (IOException e) {
            log.error("获取工作表列表失败: filePath={}", filePath, e);
        }

        return sheets;
    }

    // ==================== Excel导出 ====================

    /**
     * 20260401-导出Excel数据
     */
    public String exportExcel(List<List<Object>> data, List<String> headers, String fileName) {
        String exportDir = "/tmp/flowengine/export/";
        try {
            Files.createDirectories(Paths.get(exportDir));
        } catch (IOException e) {
            log.error("创建导出目录失败: dir={}", exportDir, e);
            return null;
        }

        String timestamp = LocalDateTime.now().format(DATE) + "_" + LocalDateTime.now().format(TIME);
        // 【2026-09-30 修复（chenweihua）】fileName 来自导出请求参数，收口到导出目录内阻断 ../ 逃逸写入（Semgrep PATH_TRAVERSAL-IN）
        String filePath = SecurityPathUtils.resolveWithinRoot(exportDir, fileName + "_" + timestamp + ".xlsx");

        try (Workbook workbook = new XSSFWorkbook();
             FileOutputStream fos = new FileOutputStream(filePath)) {
            
            Sheet sheet = workbook.createSheet("Sheet1");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.size(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers.get(i));
                cell.setCellStyle(headerStyle);
            }

            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setBorderBottom(BorderStyle.THIN);
            dataStyle.setBorderTop(BorderStyle.THIN);
            dataStyle.setBorderLeft(BorderStyle.THIN);
            dataStyle.setBorderRight(BorderStyle.THIN);

            for (int i = 0; i < data.size(); i++) {
                Row row = sheet.createRow(i + 1);
                List<Object> rowData = data.get(i);
                for (int j = 0; j < rowData.size(); j++) {
                    Cell cell = row.createCell(j);
                    Object value = rowData.get(j);
                    if (value instanceof Number) {
                        cell.setCellValue(((Number) value).doubleValue());
                    } else if (value != null) {
                        cell.setCellValue(value.toString());
                    }
                    cell.setCellStyle(dataStyle);
                }
            }

            for (int i = 0; i < headers.size(); i++) {
                sheet.autoSizeColumn(i);
            }

            workbook.write(fos);
            log.info("Excel导出成功: filePath={}", filePath);
            return filePath;

        } catch (IOException e) {
            log.error("Excel导出失败: filePath={}", filePath, e);
            return null;
        }
    }

    /**
     * 20260401-根据查询条件导出数据
     */
    public String exportByCondition(String filePath, int sheetIndex, List<String> selectedColumns, String fileName) {
        ExcelDataResult data = readExcelData(filePath, sheetIndex, 0, -1);
        if (!data.success) {
            return null;
        }

        List<String> headers = selectedColumns.isEmpty() ? data.headers : selectedColumns;
        return exportExcel(data.rows, headers, fileName);
    }

    // ==================== 工具方法 ====================

    private String getCellValue(Cell cell) {
        if (cell == null) {
            return "";
        }
        
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getLocalDateTimeCellValue().format(DT);
                }
                double value = cell.getNumericCellValue();
                if (value == Math.floor(value) && !Double.isInfinite(value)) {
                    yield String.valueOf((long) value);
                }
                yield String.valueOf(value);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue();
                } catch (Exception e) {
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            default -> "";
        };
    }

    // ==================== 内部类 ====================

    public static class ExcelDataResult {
        public boolean success;
        public String message;
        public List<String> headers;
        public List<List<Object>> rows;
        public int totalRows;
    }

    public static class DataSelectorConfig {
        private String selectorName;
        private String filePath;
        private int sheetIndex;
        private List<String> selectedColumns;
        private LocalDateTime createTime;
        private String configFile;
        
        public String getSelectorName() { return selectorName; }
        public void setSelectorName(String v) { this.selectorName = v; }
        public String getFilePath() { return filePath; }
        public void setFilePath(String v) { this.filePath = v; }
        public int getSheetIndex() { return sheetIndex; }
        public void setSheetIndex(int v) { this.sheetIndex = v; }
        public List<String> getSelectedColumns() { return selectedColumns; }
        public void setSelectedColumns(List<String> v) { this.selectedColumns = v; }
        public LocalDateTime getCreateTime() { return createTime; }
        public void setCreateTime(LocalDateTime v) { this.createTime = v; }
        public String getConfigFile() { return configFile; }
        public void setConfigFile(String v) { this.configFile = v; }
    }

    // ==================== 数据选择器 ====================

    /**
     * 20260401-保存数据选择器配置
     * @param selectorName 选择器名称
     * @param filePath Excel文件路径
     * @param sheetIndex 工作表索引
     * @param selectedColumns 选中的列
     * @param configFile 配置文件路径
     * @return 是否保存成功
     */
    public boolean saveDataSelector(String selectorName, String filePath, Integer sheetIndex,
                                     List<String> selectedColumns, String configFile) {
        try {
            DataSelectorConfig config = new DataSelectorConfig();
            config.setSelectorName(selectorName);
            config.setFilePath(filePath);
            config.setSheetIndex(sheetIndex != null ? sheetIndex : 0);
            config.setSelectedColumns(selectedColumns);
            config.setConfigFile(configFile);
            config.setCreateTime(LocalDateTime.now());

            // 保存到配置文件
            String configDir = "/tmp/flowengine/selectors/";
            Files.createDirectories(Paths.get(configDir));
            // 【2026-09-30 修复（chenweihua）】selectorName 来自保存请求参数，收口到配置目录内阻断 ../ 逃逸写入（Semgrep PATH_TRAVERSAL-IN）
            String configPath = SecurityPathUtils.resolveWithinRoot(configDir, selectorName + ".json");

            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            sb.append("  \"selectorName\": \"").append(selectorName).append("\",\n");
            sb.append("  \"filePath\": \"").append(filePath).append("\",\n");
            sb.append("  \"sheetIndex\": ").append(config.getSheetIndex()).append(",\n");
            sb.append("  \"selectedColumns\": [");
            if (selectedColumns != null && !selectedColumns.isEmpty()) {
                for (int i = 0; i < selectedColumns.size(); i++) {
                    sb.append("\"").append(selectedColumns.get(i)).append("\"");
                    if (i < selectedColumns.size() - 1) sb.append(", ");
                }
            }
            sb.append("],\n");
            sb.append("  \"configFile\": \"").append(configFile).append("\",\n");
            sb.append("  \"createTime\": \"").append(config.getCreateTime().format(DT)).append("\"\n");
            sb.append("}");

            Files.writeString(Paths.get(configPath), sb.toString());
            log.info("保存数据选择器成功: selectorName={}, path={}", selectorName, configPath);
            return true;
        } catch (Exception e) {
            log.error("保存数据选择器失败: selectorName={}", selectorName, e);
            return false;
        }
    }

    /**
     * 20260401-获取数据选择器列表
     * @param configDir 配置目录
     * @return 数据选择器配置列表
     */
    public List<DataSelectorConfig> getDataSelectorList(String configDir) {
        List<DataSelectorConfig> selectors = new ArrayList<>();
        String dir = configDir != null ? configDir : "/tmp/flowengine/selectors/";

        try {
            Path path = Paths.get(dir);
            if (!Files.exists(path) || !Files.isDirectory(path)) {
                return selectors;
            }

            Files.list(path)
                .filter(p -> p.toString().endsWith(".json"))
                .forEach(file -> {
                    try {
                        String content = Files.readString(file);
                        DataSelectorConfig config = parseDataSelectorConfig(content);
                        if (config != null) {
                            selectors.add(config);
                        }
                    } catch (Exception e) {
                        log.warn("解析数据选择器配置文件失败: file={}", file, e);
                    }
                });
        } catch (IOException e) {
            log.error("获取数据选择器列表失败: dir={}", dir, e);
        }

        return selectors;
    }

    /**
     * 20260401-解析数据选择器配置
     */
    private DataSelectorConfig parseDataSelectorConfig(String json) {
        try {
            DataSelectorConfig config = new DataSelectorConfig();
            // 简化解析：从JSON中提取字段
            // 实际可以使用Jackson等工具解析
            if (json.contains("\"selectorName\"")) {
                int start = json.indexOf("\"selectorName\"") + 15;
                int end = json.indexOf("\"", start);
                config.setSelectorName(json.substring(start, end));
            }
            if (json.contains("\"filePath\"")) {
                int start = json.indexOf("\"filePath\"") + 12;
                int end = json.indexOf("\"", start);
                config.setFilePath(json.substring(start, end));
            }
            if (json.contains("\"sheetIndex\"")) {
                int start = json.indexOf("\"sheetIndex\"") + 14;
                int end = json.indexOf(",", start);
                config.setSheetIndex(Integer.parseInt(json.substring(start, end).trim()));
            }
            return config;
        } catch (Exception e) {
            log.error("解析数据选择器配置失败: json={}", json, e);
            return null;
        }
    }

    // ==================== 20260603 Excel单元格位置和子表功能 ====================

    /**
     * 20260603-保存Excel单元格位置
     * 对应j系统 saveExcelOaCellPosition
     */
    public void saveExcelCellPosition(String uniqueId, String fileNum, String sheetName,
                                      String cellColmn, Integer cellRowNum, String cellValue) {
        FeExcelCellPositionPO existing = cellPositionMapper.selectByCondition(uniqueId, fileNum, sheetName, cellColmn);

        if (existing != null) {
            existing.setCellRowNum(cellRowNum);
            existing.setCellValue(cellValue);
            existing.setUpdateTime(LocalDateTime.now());
            existing.setUpdateBy("system");
            cellPositionMapper.update(existing);
        } else {
            FeExcelCellPositionPO po = new FeExcelCellPositionPO();
            po.setUniqueId(uniqueId);
            po.setFileNum(fileNum);
            po.setSheetName(sheetName);
            po.setCellColmn(cellColmn);
            po.setCellRowNum(cellRowNum);
            po.setCellValue(cellValue);
            po.setCreateBy("system");
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateBy("system");
            po.setUpdateTime(LocalDateTime.now());
            po.setDelFlag("0");
            po.setTenantCode("0");
            cellPositionMapper.insert(po);
        }
        log.info("[ExcelCellPosition] 保存单元格位置: fileNum={}, sheet={}, cell={}, row={}",
                fileNum, sheetName, cellColmn, cellRowNum);
    }

    /**
     * 20260603-获取Excel单元格位置
     * 对应j系统 getExcelOaCellPosition
     */
    public FeExcelCellPositionPO getExcelCellPosition(String uniqueId, String fileNum, String sheetName, String cellColmn) {
        return cellPositionMapper.selectByCondition(uniqueId, fileNum, sheetName, cellColmn);
    }

    /**
     * 20260603-删除Excel单元格位置
     * 对应j系统 delExcelOaCellOLAPosition
     */
    public void deleteExcelCellPosition(String fileNum, String sheetName, String cellColmn, Integer cellRowNum) {
        cellPositionMapper.deleteByFileAndCell(fileNum, sheetName, cellColmn, cellRowNum);
        log.info("[ExcelCellPosition] 删除单元格位置: fileNum={}, sheet={}, cell={}, row={}",
                fileNum, sheetName, cellColmn, cellRowNum);
    }

    /**
     * 20260603-保存子表配置
     * 对应j系统 saveSubTableColumn
     */
    public void saveSubTableColumn(String fileId, String excelColumn, Integer startRowNum, Integer endRowNum) {
        FeExcelSubtablePO po = new FeExcelSubtablePO();
        po.setFileId(fileId);
        po.setExcelColumn(excelColumn);
        po.setStartNum(startRowNum);
        po.setEndNum(endRowNum);
        po.setCreateBy("system");
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy("system");
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");
        po.setTenantCode("0");
        subtableMapper.insert(po);
        log.info("[ExcelSubtable] 保存子表配置: fileId={}, column={}, start={}, end={}",
                fileId, excelColumn, startRowNum, endRowNum);
    }

    /**
     * 20260603-查询子表配置
     * 对应j系统 findSubTableColumn
     */
    public FeExcelSubtablePO getSubTableColumn(Long id) {
        return subtableMapper.selectById(id);
    }

    /**
     * 20260603-获取文件的所有子表配置
     * 对应j系统 findExcelSubTableColumn
     */
    public List<FeExcelSubtablePO> getSubTablesByFileId(String fileId) {
        return subtableMapper.selectByFileId(fileId);
    }

    /**
     * 20260603-检查子表配置是否存在
     * 对应j系统 findExcelSubTableColumn
     */
    public boolean hasSubTableConfig(String fileId, String excelColumn, Integer startRowNum, Integer endRowNum) {
        int count = subtableMapper.countByCondition(fileId, excelColumn, startRowNum, endRowNum);
        return count > 0;
    }

    /**
     * 20260603-删除子表配置
     * 对应j系统 delSubTableColumnData
     */
    public void deleteSubTableColumn(Long id) {
        subtableMapper.deleteById(id);
        log.info("[ExcelSubtable] 删除子表配置: id={}", id);
    }

    /**
     * 20260603-删除指定行范围的子表数据
     * 对应j系统 delAllSubTableColumnData
     */
    public void deleteSubTableColumnByRange(String fileId, String excelColumn, Integer rowNum) {
        subtableMapper.deleteByFileAndColumn(fileId, excelColumn, rowNum);
        log.info("[ExcelSubtable] 删除行范围子表数据: fileId={}, column={}, row={}", fileId, excelColumn, rowNum);
    }
}
