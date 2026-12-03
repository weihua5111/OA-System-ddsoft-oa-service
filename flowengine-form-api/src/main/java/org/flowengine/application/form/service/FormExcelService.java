package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import cn.idev.excel.FastExcel;
import cn.idev.excel.ExcelWriter;
import cn.idev.excel.write.metadata.WriteSheet;
import org.flowengine.application.form.dto.FormDetailDataVO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.ExcelFormulaGuard;

/**
 * Excel导入导出服务
 * 迁移自 jeespring-formdesign 中的 Excel 导出功能
 */
@Service
@RequiredArgsConstructor
public class FormExcelService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormExcelService.class);

    private final FormDataReportApplicationService formDataReportService;

    /**
     * 导出表单明细数据到 Excel
     */
    public void exportFormDetailData(Integer formId, String userId, String deptId,
                                     String startTime, String endTime, HttpServletResponse response) {
        try {
            FormDetailDataVO detailData = formDataReportService.getFormDetailData(formId, userId, deptId, startTime, endTime);
            List<Map<String, Object>> dataList = detailData != null ? detailData.getData() : Collections.emptyList();
            List<Map<String, Object>> columnList = detailData != null ? detailData.getColumn() : Collections.emptyList();

            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            String fileName = URLEncoder.encode("表单明细数据", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
            response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

            ExcelWriter excelWriter = FastExcel.write(response.getOutputStream()).build();
            WriteSheet writeSheet = FastExcel.writerSheet("表单明细数据").build();
            
            // 构建表头 - 从 columnList 动态获取
            List<List<String>> headList = new ArrayList<>();
            List<String> headerKeys = new ArrayList<>();
            if (columnList != null) {
                for (Map<String, Object> col : columnList) {
                    for (Map.Entry<String, Object> entry : col.entrySet()) {
                        // 公式注入防护：动态表头来自表单配置，转义危险前缀
                        headList.add(List.of(ExcelFormulaGuard.safe(
                                entry.getValue() != null ? entry.getValue().toString() : entry.getKey())));
                        headerKeys.add(entry.getKey());
                    }
                }
            } else {
                // 默认表头
                headList.add(List.of("用户名称"));
                headList.add(List.of("部门"));
                headList.add(List.of("创建时间"));
            }
            
            // 构建数据
            List<List<Object>> dataRows = new ArrayList<>();
            if (dataList != null) {
                for (Map<String, Object> data : dataList) {
                    List<Object> row = new ArrayList<>();
                    if (columnList == null) {
                        // 默认字段
                        row.add(firstNonNull(data, "user_name", "userName"));
                        row.add(firstNonNull(data, "dept_name", "deptName"));
                        row.add(firstNonNull(data, "create_time", "createTime"));
                    } else {
                        // 动态字段：表单数据用户可控，字符串值转义；数值/日期类型保持原样
                        for (String key : headerKeys) {
                            row.add(ExcelFormulaGuard.safeIfString(data.get(key)));
                        }
                    }
                    dataRows.add(row);
                }
            }

            excelWriter.write(dataRows, writeSheet);
            excelWriter.finish();
        } catch (IOException e) {
            log.error("导出 Excel 失败", e);
            throw new ServiceException("导出 Excel 失败: " + e.getMessage());
        }
    }

    /**
     * 导入表单数据
     *
     * 功能待实现：需要与动态表引擎集成
     * 依赖：DynamicTableService.importData(formId, excelData)
     */
    public List<Map<String, Object>> importFormData(Integer formId, byte[] excelData) {
        log.warn("Excel数据导入功能待实现: formId={}", formId);
        return Collections.emptyList();
    }

    private static String firstNonNull(Map<String, Object> row, String key1, String key2) {
        Object v = row.get(key1);
        if (v == null) {
            v = row.get(key2);
        }
        return v != null ? String.valueOf(v) : "";
    }
}
