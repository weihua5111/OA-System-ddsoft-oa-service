package org.flowengine.workflow.application.workflow.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.alibaba.excel.write.metadata.style.WriteCellStyle;
import com.alibaba.excel.write.style.HorizontalCellStyleStrategy;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.flowengine.workflow.application.workflow.dto.ExportFlowDataDTO;
import org.flowengine.workflow.domain.gateway.OssUploadGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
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

    private final InstInfoRepository instInfoRepository;
    private final OssUploadGateway ossUploadGateway;

    private static final DateTimeFormatter FILE_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 导出查询的最大行数上限。历史实现只从数据库取 10,000 条后在内存过滤，
     * 数据规模增长时先加载大量实体再丢弃，堆内存和响应时间都不可控。
     */
    private static final int MAX_EXPORT_ROWS = 10_000;

    /**
     * 导出流程数据到Excel（无数据范围限制，仅限内部/管理员链路调用）。
     */
    public void exportFlowData(ExportFlowDataDTO params, HttpServletResponse response) throws IOException {
        exportFlowData(params, response, null);
    }

    /**
     * 导出流程数据到Excel。
     *
     * @param starterIds 数据范围限定发起人白名单；null/空集合表示不限（管理员全量）。
     */
    public void exportFlowData(ExportFlowDataDTO params, HttpServletResponse response,
                               Collection<String> starterIds) throws IOException {
        log.info("导出流程数据: flowId={}, 限定发起人={}人, startDate={}, endDate={}",
                params.getFlowId(), starterIds == null ? 0 : starterIds.size(),
                params.getStartDate(), params.getEndDate());

        List<InstInfo> dataList = queryFlowData(params, starterIds);
        writeExcelResponse(dataList, response, params.getFlowName());
    }

    /**
     * 导出流程数据到OSS并返回URL（无数据范围限制，仅限内部/管理员链路调用）。
     */
    public String exportFlowDataToOss(ExportFlowDataDTO params) throws IOException {
        return exportFlowDataToOss(params, null);
    }

    /**
     * 导出流程数据到OSS并返回URL。
     *
     * @param starterIds 数据范围限定发起人白名单；null/空集合表示不限（管理员全量）。
     */
    public String exportFlowDataToOss(ExportFlowDataDTO params, Collection<String> starterIds) throws IOException {
        log.info("导出流程数据到OSS: flowId={}, 限定发起人={}人",
                params.getFlowId(), starterIds == null ? 0 : starterIds.size());

        List<InstInfo> dataList = queryFlowData(params, starterIds);
        byte[] excelData = generateExcelData(dataList);

        String fileName = generateFileName(params.getFlowName());
        String ossPath = "excel/export/" + fileName;
        String url = ossUploadGateway.upload(excelData, ossPath, fileName);

        log.info("导出Excel到OSS成功: path={}, url={}", ossPath, url);
        return url;
    }

    /**
     * 查询流程数据。
     * <p>
     * 20261015-审计整改（P1-05）：行级数据范围与日期区间全部下推到 SQL，
     * 应用层不再"先拉满再在内存里筛"。发起人白名单是导出接口的数据权限边界，
     * 必须由数据库保证，而不是靠这里一次 stream().filter() 写对了。
     *
     * @param starterIds 发起人白名单；null 或空集合表示不限（管理员全量）。
     *                   <b>非空即过滤</b>：要表达"什么都导不到"须显式传不可命中的集合。
     */
    private List<InstInfo> queryFlowData(ExportFlowDataDTO params, Collection<String> starterIds) {
        return instInfoRepository.findForExport(
                params.getFlowId(),
                starterIds,
                parseDate(params.getStartDate()),
                parseDate(params.getEndDate()),
                0,
                MAX_EXPORT_ROWS);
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
     * 生成Excel字节数据
     */
    private byte[] generateExcelData(List<InstInfo> dataList) throws IOException {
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
    private void writeExcelResponse(List<InstInfo> dataList,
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
    private List<List<Object>> createExcelDataList(List<InstInfo> dataList) {
        List<List<Object>> data = new ArrayList<>();

        for (InstInfo item : dataList) {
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
