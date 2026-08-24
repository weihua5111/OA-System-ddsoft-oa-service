package org.flowengine.workflow.application.workflow.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.alibaba.excel.write.metadata.style.WriteCellStyle;
import com.alibaba.excel.write.style.HorizontalCellStyleStrategy;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.flowengine.workflow.application.workflow.dto.ExportFlowDataDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 文档处理服务 - Excel导出
 */
@Service
@RequiredArgsConstructor
public class DocumentProcessingService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DocumentProcessingService.class);

    private final InstInfoMapper instInfoMapper;
    private final IOssUploadService ossUploadService;

    private static final DateTimeFormatter FILE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 导出流程数据到Excel
     */
    public void exportFlowData(ExportFlowDataDTO params, HttpServletResponse response) throws IOException {
        log.info("导出流程数据: flowId={}, startDate={}, endDate={}",
                params.getFlowId(), params.getStartDate(), params.getEndDate());

        List<InstInfoPO> dataList = queryFlowData(params);
        writeExcelResponse(dataList, response, params.getFlowName());
    }

    /**
     * 导出流程数据到OSS并返回URL
     */
    public String exportFlowDataToOss(ExportFlowDataDTO params) throws IOException {
        log.info("导出流程数据到OSS: flowId={}", params.getFlowId());

        List<InstInfoPO> dataList = queryFlowData(params);
        byte[] excelData = generateExcelData(dataList);

        String fileName = generateFileName(params.getFlowName());
        String ossPath = "excel/export/" + fileName;
        String url = ossUploadService.upload(excelData, ossPath, fileName);

        log.info("导出Excel到OSS成功: path={}, url={}", ossPath, url);
        return url;
    }

    /**
     * 查询流程数据
     */
    private List<InstInfoPO> queryFlowData(ExportFlowDataDTO params) {
        List<InstInfoPO> dataList;

        if (params.getFlowId() != null && !params.getFlowId().isEmpty()) {
            dataList = instInfoMapper.selectByProcIdWithPage(params.getFlowId(), 0, 10000);
        } else {
            dataList = instInfoMapper.selectAll(0, 10000);
        }

        // 过滤日期范围
        if (params.getStartDate() != null || params.getEndDate() != null) {
            LocalDateTime startDate = parseDate(params.getStartDate());
            LocalDateTime endDate = parseDate(params.getEndDate());
            dataList = filterByDateRange(dataList, startDate, endDate);
        }

        return dataList;
    }

    /**
     * 解析日期字符串
     */
    private LocalDateTime parseDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateStr, DATE_FORMAT);
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(dateStr + " 00:00:00", DATE_FORMAT);
            } catch (Exception e2) {
                log.warn("日期解析失败: {}", dateStr);
                return null;
            }
        }
    }

    /**
     * 按日期范围过滤
     */
    private List<InstInfoPO> filterByDateRange(List<InstInfoPO> list,
                                               LocalDateTime startDate,
                                               LocalDateTime endDate) {
        if (list == null || list.isEmpty()) {
            return list;
        }

        List<InstInfoPO> filtered = new ArrayList<>();
        for (InstInfoPO item : list) {
            LocalDateTime createTime = item.getCreateTime();
            if (createTime == null) {
                continue;
            }

            boolean matches = true;
            if (startDate != null && createTime.isBefore(startDate)) {
                matches = false;
            }
            if (endDate != null && createTime.isAfter(endDate)) {
                matches = false;
            }

            if (matches) {
                filtered.add(item);
            }
        }

        return filtered;
    }

    /**
     * 生成Excel字节数据
     */
    private byte[] generateExcelData(List<InstInfoPO> dataList) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        EasyExcel.write(outputStream)
                .registerWriteHandler(createStyleStrategy())
                .head(createExcelHeader())
                .sheet("流程数据")
                .doWrite(createExcelDataList(dataList));

        return outputStream.toByteArray();
    }

    /**
     * 写入HTTP响应
     */
    private void writeExcelResponse(List<InstInfoPO> dataList,
                                    HttpServletResponse response,
                                    String fileName) throws IOException {
        String baseName = (fileName != null && !fileName.isEmpty()) ? fileName : "流程数据导出";
        String encodedFileName = URLEncoder.encode(baseName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment;filename=" + encodedFileName + ".xlsx");

        EasyExcel.write(response.getOutputStream())
                .registerWriteHandler(createStyleStrategy())
                .head(createExcelHeader())
                .sheet("流程数据")
                .doWrite(createExcelDataList(dataList));
    }

    /**
     * 创建样式策略
     */
    private HorizontalCellStyleStrategy createStyleStrategy() {
        WriteCellStyle headerStyle = new WriteCellStyle();
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setHorizontalAlignment(HorizontalAlignment.CENTER);

        WriteCellStyle contentStyle = new WriteCellStyle();
        contentStyle.setHorizontalAlignment(HorizontalAlignment.LEFT);

        return new HorizontalCellStyleStrategy(headerStyle, contentStyle);
    }

    /**
     * 创建Excel表头
     */
    private List<List<String>> createExcelHeader() {
        List<List<String>> header = new ArrayList<>();
        header.add(Arrays.asList("实例ID", "流程名称", "流水号", "发起人", "发起时间", "状态", "当前步骤", "紧急程度"));
        return header;
    }

    /**
     * 创建Excel数据列表
     */
    private List<List<Object>> createExcelDataList(List<InstInfoPO> dataList) {
        List<List<Object>> data = new ArrayList<>();

        for (InstInfoPO item : dataList) {
            List<Object> row = new ArrayList<>();
            row.add(item.getInstId());
            row.add(item.getName());
            row.add(item.getSn());
            row.add(item.getStarter());
            row.add(item.getCreateTime() != null ? item.getCreateTime().format(DATE_FORMAT) : "");
            row.add(getStatusText(item.getStatus()));
            row.add(item.getCurrentStepName());
            row.add(getUrgencyText(item.getUrgency()));
            data.add(row);
        }

        return data;
    }

    /**
     * 获取状态文本
     */
    private String getStatusText(Integer status) {
        if (status == null) return "";
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "进行中";
            case 2 -> "已完成";
            case 3 -> "已撤销";
            case 4 -> "已驳回";
            default -> "未知";
        };
    }

    /**
     * 获取紧急程度文本
     */
    private String getUrgencyText(String urgency) {
        if (urgency == null) return "";
        return switch (urgency) {
            case "1" -> "非常紧急";
            case "2" -> "紧急";
            case "3" -> "普通";
            default -> urgency;
        };
    }

    /**
     * 生成文件名
     */
    private String generateFileName(String customName) {
        String baseName = (customName != null && !customName.isEmpty()) ? customName : "流程数据导出";
        return baseName + "_" + LocalDateTime.now().format(FILE_DATE_FORMAT) + ".xlsx";
    }
}
