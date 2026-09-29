package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeExcelService;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelCellPositionPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeExcelSubtablePO;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260401-Excel数据处理 Controller
 * 实现：Excel数据选择器、数据读取、导出功能
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/excel")
public class FileExcelController {

    private final FeExcelService excelService;

    public FileExcelController(FeExcelService excelService) {
        this.excelService = excelService;
    }

    private static final String UPLOAD_DIR = "/tmp/flowengine/file/";

    /** Excel 相关文件的临时工作区根目录（导出、数据选择器配置均落在这里） */
    private static final String TEMP_ROOT = "/tmp/flowengine/";

    /**
     * 将外部传入的文件路径收口到允许的根目录内。
     * 读取类接口直接以请求参数为文件路径，若不校验即可读取服务器任意文件（配置、证书、密钥），
     * 因此统一要求路径落在临时工作区或统一存储根目录之内，其余一律拒绝。
     */
    private String resolveSafePath(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("文件路径不能为空");
        }
        for (String root : new String[] {TEMP_ROOT, FileStorageUtils.getBasePath()}) {
            try {
                return SecurityPathUtils.resolveWithinRoot(root, filePath);
            } catch (IllegalArgumentException ignored) {
                // 未落在当前根目录内，继续尝试下一个合法根目录
            }
        }
        throw new IllegalArgumentException("非法的文件路径，禁止访问允许目录之外的位置");
    }

    /**
     * 20260401-读取Excel数据
     */
    @GetMapping("/read")
    public R<?> readExcelData(
            @RequestParam String filePath,
            @RequestParam(required = false, defaultValue = "0") int sheetIndex,
            @RequestParam(required = false, defaultValue = "0") int startRow,
            @RequestParam(required = false, defaultValue = "-1") int endRow) {
        try {
            String safePath = resolveSafePath(filePath);
            FeExcelService.ExcelDataResult result = excelService.readExcelData(safePath, sheetIndex, startRow, endRow);
            if (result.success) {
                return R.ok(result);
            } else {
                return R.fail(result.message);
            }
        } catch (Exception e) {
            log.error("读取Excel失败", e);
            return R.fail("读取失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-读取Excel子表数据
     */
    @GetMapping("/read-subtable")
    public R<?> readSubTableExcelData(
            @RequestParam String filePath,
            @RequestParam String sheetName) {
        try {
            String safePath = resolveSafePath(filePath);
            FeExcelService.ExcelDataResult result = excelService.readSubTableExcelData(safePath, sheetName);
            if (result.success) {
                return R.ok(result);
            } else {
                return R.fail(result.message);
            }
        } catch (Exception e) {
            log.error("读取子表失败", e);
            return R.fail("读取失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-获取工作表列表
     */
    @GetMapping("/sheets")
    public R<?>  getSheetNames(@RequestParam String filePath) {
        try {
            List<String> sheets = excelService.getSheetNames(resolveSafePath(filePath));
            return R.ok(sheets);
        } catch (Exception e) {
            log.error("获取工作表列表失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-保存数据选择器
     */
    @PostMapping("/data-selector/save")
    public R<?>  saveDataSelector(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String selectorName = (String) params.get("selectorName");
            String filePath = (String) params.get("filePath");
            Integer sheetIndex = (Integer) params.get("sheetIndex");
            @SuppressWarnings("unchecked")
            List<String> selectedColumns = (List<String>) params.get("selectedColumns");
            
            boolean success = excelService.saveDataSelector(selectorName, resolveSafePath(filePath), sheetIndex, selectedColumns, userId);
            if (success) {
                return R.ok(true);
            } else {
                return R.fail("保存失败");
            }
        } catch (Exception e) {
            log.error("保存数据选择器失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260604-获取数据选择器列表（兼容前端 /fe/excel/dataSelector/list）
     */
    @GetMapping("/dataSelector/list")
    public R<?> getDataSelectorListCompat() {
        return getDataSelectorList();
    }

    /**
     * 20260401-获取数据选择器列表
     */
    @GetMapping("/data-selector/list")
    public R<?>  getDataSelectorList() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<FeExcelService.DataSelectorConfig> configs = excelService.getDataSelectorList(userId);
            return R.ok(configs);
        } catch (Exception e) {
            log.error("获取数据选择器列表失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-导出Excel
     */
    @PostMapping("/export")
    public R<?>  exportExcel(@RequestBody Map<String, Object> params) {
        try {
            @SuppressWarnings("unchecked")
            List<List<Object>> data = (List<List<Object>>) params.get("data");
            @SuppressWarnings("unchecked")
            List<String> headers = (List<String>) params.get("headers");
            String fileName = (String) params.get("fileName");
            
            String exportPath = excelService.exportExcel(data, headers, fileName);
            if (exportPath != null) {
                Map<String, Object> result = new HashMap<>();
                result.put("path", exportPath);
                result.put("fileName", new File(exportPath).getName());
                return R.ok(result);
            } else {
                return R.fail("导出失败");
            }
        } catch (Exception e) {
            log.error("导出Excel失败", e);
            return R.fail("导出失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-根据条件导出
     */
    @PostMapping("/export-by-condition")
    public R<?>  exportByCondition(@RequestBody Map<String, Object> params) {
        try {
            String filePath = (String) params.get("filePath");
            Integer sheetIndex = (Integer) params.get("sheetIndex");
            @SuppressWarnings("unchecked")
            List<String> selectedColumns = (List<String>) params.get("selectedColumns");
            String fileName = (String) params.get("fileName");
            
            String exportPath = excelService.exportByCondition(resolveSafePath(filePath), sheetIndex, selectedColumns, fileName);
            if (exportPath != null) {
                Map<String, Object> result = new HashMap<>();
                result.put("path", exportPath);
                result.put("fileName", new File(exportPath).getName());
                return R.ok(result);
            } else {
                return R.fail("导出失败");
            }
        } catch (Exception e) {
            log.error("条件导出失败", e);
            return R.fail("导出失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-下载导出的Excel
     */
    @GetMapping("/download/{fileName}")
    public void downloadExcel(@PathVariable String fileName, HttpServletResponse response) {
        try {
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：白名单校验 + 归一化根内校验，阻断 ../ 越权下载
            SecurityPathUtils.validateSegment(fileName, "fileName");
            String filePath = SecurityPathUtils.resolveWithinRoot(UPLOAD_DIR, fileName);
            File file = new File(filePath);
            if (!file.exists()) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + java.net.URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader("Content-Length", String.valueOf(file.length()));
            Files.copy(file.toPath(), response.getOutputStream());
        } catch (Exception e) {
            log.error("下载Excel失败", e);
        }
    }

    // ==================== 20260603 Excel单元格位置和子表功能 ====================

    /**
     * 20260603-保存Excel单元格位置
     * POST /fe/file/excel/cell-position/save
     */
    @PostMapping("/cell-position/save")
    public R<?>  saveCellPosition(@RequestBody Map<String, Object> params) {
        try {
            String uniqueId = params.get("uniqueId") != null ? params.get("uniqueId").toString() : null;
            String fileNum = params.get("fileNum") != null ? params.get("fileNum").toString() : "";
            String sheetName = params.get("sheetName") != null ? params.get("sheetName").toString() : "";
            String cellColmn = params.get("cellColmn") != null ? params.get("cellColmn").toString() : "";
            Integer cellRowNum = params.get("cellRowNum") != null ? Integer.parseInt(params.get("cellRowNum").toString()) : 0;
            String cellValue = params.get("cellValue") != null ? params.get("cellValue").toString() : "";

            excelService.saveExcelCellPosition(uniqueId, fileNum, sheetName, cellColmn, cellRowNum, cellValue);
            return R.ok();
        } catch (Exception e) {
            log.error("保存单元格位置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取Excel单元格位置
     * GET /fe/file/excel/cell-position
     */
    @GetMapping("/cell-position")
    public R<?> getCellPosition(@RequestParam(required = false) String uniqueId,
                               @RequestParam String fileNum,
                               @RequestParam String sheetName,
                               @RequestParam String cellColmn) {
        try {
            FeExcelCellPositionPO position = excelService.getExcelCellPosition(uniqueId, fileNum, sheetName, cellColmn);
            return R.ok(position);
        } catch (Exception e) {
            log.error("获取单元格位置失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除Excel单元格位置
     * DELETE /fe/file/excel/cell-position
     */
    @DeleteMapping("/cell-position")
    public R<?>  deleteCellPosition(@RequestParam String fileNum,
                                      @RequestParam String sheetName,
                                      @RequestParam String cellColmn,
                                      @RequestParam(required = false) Integer cellRowNum) {
        try {
            excelService.deleteExcelCellPosition(fileNum, sheetName, cellColmn, cellRowNum);
            return R.ok();
        } catch (Exception e) {
            log.error("删除单元格位置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-保存子表配置
     * POST /fe/file/excel/subtable/save
     */
    @PostMapping("/subtable/save")
    public R<?>  saveSubTable(@RequestBody Map<String, Object> params) {
        try {
            String fileId = params.get("fileId") != null ? params.get("fileId").toString() : "";
            String excelColumn = params.get("excelColumn") != null ? params.get("excelColumn").toString() : "";
            Integer startRowNum = params.get("startRowNum") != null ? Integer.parseInt(params.get("startRowNum").toString()) : 0;
            Integer endRowNum = params.get("endRowNum") != null ? Integer.parseInt(params.get("endRowNum").toString()) : 0;

            excelService.saveSubTableColumn(fileId, excelColumn, startRowNum, endRowNum);
            return R.ok();
        } catch (Exception e) {
            log.error("保存子表配置失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取子表配置
     * GET /fe/file/excel/subtable/{id}
     */
    @GetMapping("/subtable/{id}")
    public R<?> getSubTable(@PathVariable Long id) {
        try {
            FeExcelSubtablePO subtable = excelService.getSubTableColumn(id);
            return R.ok(subtable);
        } catch (Exception e) {
            log.error("获取子表配置失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取文件的所有子表配置
     * GET /fe/file/excel/subtable/file/{fileId}
     */
    @GetMapping("/subtable/file/{fileId}")
    public R<?> getSubTablesByFile(@PathVariable String fileId) {
        try {
            List<FeExcelSubtablePO> subtables = excelService.getSubTablesByFileId(fileId);
            return R.ok(subtables);
        } catch (Exception e) {
            log.error("获取子表配置失败", e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除子表配置
     * DELETE /fe/file/excel/subtable/{id}
     */
    @DeleteMapping("/subtable/{id}")
    public R<?>  deleteSubTable(@PathVariable Long id) {
        try {
            excelService.deleteSubTableColumn(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除子表配置失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除指定行范围的子表数据
     * DELETE /fe/file/excel/subtable/range
     */
    @DeleteMapping("/subtable/range")
    public R<?>  deleteSubTableByRange(@RequestParam String fileId,
                                         @RequestParam String excelColumn,
                                         @RequestParam Integer rowNum) {
        try {
            excelService.deleteSubTableColumnByRange(fileId, excelColumn, rowNum);
            return R.ok();
        } catch (Exception e) {
            log.error("删除子表数据失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}
