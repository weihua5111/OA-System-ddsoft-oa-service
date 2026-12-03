package org.flowengine.workflow.application.workflow.service;

import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import org.flowengine.workflow.application.workflow.dto.LedgerDataQueryDTO;
import org.flowengine.workflow.application.workflow.dto.LedgerDataResponseDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowLedgerConfigMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link FlowLedgerExportService#exportToExcel} 公式注入防护行为契约测试。
 *
 * <p>锁定 2026-12-03 接入的防护逻辑：写出前对 {@code dataList} 每个字符串单元格调用
 * {@code ExcelFormulaGuard.safeIfString}，危险前缀（= + - @ 等）前置单引号中和，
 * 安全文本与数值/日期等非字符串类型原样保留，null 行跳过。
 *
 * <p>用静态 mock 拦截 {@code ExcelUtil.getWriter} 返回 mock writer，避免真实写 xlsx 文件；
 * 断言针对的是传入 writer 的同一批 dataList（原地转义），不是 mock 出来的假绿。
 */
@ExtendWith(MockitoExtension.class)
@Tag("local")
@Tag("dev")
class FlowLedgerExportServiceTest {

    @Mock
    private FlowLedgerConfigMapper configMapper;
    @Mock
    private FlowLedgerDataService ledgerDataService;
    @Mock
    private HttpServletResponse response;
    @InjectMocks
    private FlowLedgerExportService service;

    @Test
    @DisplayName("Excel 导出前转义危险公式前缀，保留安全文本与数值类型")
    void exportToExcel_shouldEscapeFormulaInjection() throws IOException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("formula", "=HYPERLINK(\"http://evil\",\"click\")");
        row.put("plus", "+cmd");
        row.put("at", "@SUM(A1)");
        row.put("minus", "-123");
        row.put("safe", "张三");
        row.put("num", 123);

        List<Map<String, Object>> dataList = new ArrayList<>();
        dataList.add(null); // 覆盖 null 行跳过分支
        dataList.add(row);

        LedgerDataResponseDTO dto = new LedgerDataResponseDTO();
        dto.setList(dataList);
        when(ledgerDataService.queryLedgerData(any())).thenReturn(dto);
        when(response.getOutputStream()).thenReturn(mock(ServletOutputStream.class));

        ExcelWriter writer = mock(ExcelWriter.class);
        try (MockedStatic<ExcelUtil> excel = mockStatic(ExcelUtil.class)) {
            excel.when(() -> ExcelUtil.getWriter(true)).thenReturn(writer);

            service.exportToExcel(new LedgerDataQueryDTO(), response);
        }

        // 危险前缀被前置单引号中和
        assertEquals("'=HYPERLINK(\"http://evil\",\"click\")", row.get("formula"));
        assertEquals("'+cmd", row.get("plus"));
        assertEquals("'@SUM(A1)", row.get("at"));
        assertEquals("'-123", row.get("minus"));
        // 安全文本与数值类型不被误伤
        assertEquals("张三", row.get("safe"));
        assertEquals(123, row.get("num"));
        // 写入的正是转义后的同一批数据
        verify(writer).write(eq(dataList), eq(true));
    }
}
