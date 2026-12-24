package org.flowengine.workai.application.service;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.flowengine.common.core.exception.ServiceException;

/**
 * 知识库文档解析器。20261221-chenweihua：支持纯文本 / Markdown / CSV / JSON / HTML、
 * PDF（PDFBox）、DOCX 与 XLSX（Apache POI）；其余格式给出明确提示，不依赖外部服务。
 */
public final class AiDocParser {

    private static final int MAX_CHARS = 200_000;

    private AiDocParser() {
    }

    public static String parse(String fileName, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new ServiceException("[AI_KB_015] 文件内容为空");
        }
        String name = fileName == null ? "" : fileName.trim();
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        try {
            String text = switch (ext) {
                case "pdf" -> parsePdf(bytes);
                case "docx" -> parseDocx(bytes);
                case "xlsx" -> parseXlsx(bytes);
                case "txt", "md", "markdown", "csv", "json", "log", "xml", "html", "htm" -> parseText(bytes, ext);
                default -> throw new ServiceException("[AI_KB_015] 暂不支持的文件类型：." + ext
                        + "（支持 txt / md / csv / json / pdf / docx / xlsx）");
            };
            text = text.replace("\r\n", "\n").replace('\r', '\n').replaceAll("[ \\t\\x0B\\f]+", " ")
                    .replaceAll("\\n{3,}", "\n\n").trim();
            if (text.isEmpty()) {
                throw new ServiceException("[AI_KB_016] 未从文件中解析到可用文本");
            }
            return text.length() > MAX_CHARS ? text.substring(0, MAX_CHARS) : text;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("[AI_KB_017] 文档解析失败："
                    + org.flowengine.workai.domain.service.AiRules.truncate(String.valueOf(e.getMessage()), 160));
        }
    }

    private static String parseText(byte[] bytes, String ext) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
            text = text.substring(1);
        }
        if ("html".equals(ext) || "htm".equals(ext)) {
            return text.replaceAll("(?is)<script[^>]*>.*?</script>", " ")
                    .replaceAll("(?is)<style[^>]*>.*?</style>", " ")
                    .replaceAll("(?s)<[^>]+>", " ").replace("&nbsp;", " ").replace("&amp;", "&")
                    .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'");
        }
        return text;
    }

    private static String parsePdf(byte[] bytes) throws Exception {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            return stripper.getText(doc);
        }
    }

    private static String parseDocx(byte[] bytes) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            for (IBodyElement el : doc.getBodyElements()) {
                if (el instanceof XWPFParagraph p) {
                    String line = p.getText();
                    if (line != null && !line.isBlank()) {
                        sb.append(line.trim()).append('\n');
                    }
                } else if (el instanceof XWPFTable table) {
                    for (XWPFTableRow row : table.getRows()) {
                        StringBuilder rowText = new StringBuilder();
                        for (XWPFTableCell cell : row.getTableCells()) {
                            String cellText = cell.getText();
                            if (cellText != null && !cellText.isBlank()) {
                                if (rowText.length() > 0) {
                                    rowText.append(" | ");
                                }
                                rowText.append(cellText.trim().replaceAll("\\s+", " "));
                            }
                        }
                        if (rowText.length() > 0) {
                            sb.append(rowText).append('\n');
                        }
                    }
                    sb.append('\n');
                }
            }
        }
        return sb.toString();
    }

    private static String parseXlsx(byte[] bytes) throws Exception {
        StringBuilder sb = new StringBuilder();
        DataFormatter formatter = new DataFormatter(Locale.ROOT);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            for (int i = 0; i < wb.getNumberOfSheets(); i++) {
                Sheet sheet = wb.getSheetAt(i);
                sb.append("【工作表：").append(sheet.getSheetName()).append("】\n");
                for (Row row : sheet) {
                    StringBuilder line = new StringBuilder();
                    short last = row.getLastCellNum();
                    for (int c = 0; c < last; c++) {
                        Cell cell = row.getCell(c);
                        String val = cell == null ? "" : formatter.formatCellValue(cell).trim();
                        if (!val.isEmpty()) {
                            if (line.length() > 0) {
                                line.append(" | ");
                            }
                            line.append(val);
                        }
                    }
                    if (line.length() > 0) {
                        sb.append(line).append('\n');
                    }
                }
                sb.append('\n');
            }
        }
        return sb.toString();
    }
}