package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextShape;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeConversionDTO.ConversionResultDTO;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeConversionService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDocumentFileService;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 20261114-chenweihua：文档封面生成服务。
 *
 * <p>用途：文库首页的文档卡片要显示「第一页」缩略封面，封面在文件上传完成时异步生成，
 * 落盘为 JPEG 且不超过 30KB，地址写回 {@code fe_file_manager.cover_url}。</p>
 *
 * <p>三级兜底（按成本从低到高，任一级成功即停止）：
 * <ol>
 *   <li><b>PDF / 图片</b>：本机直接处理。PDF 复用 {@link FePdfCoverService}（PDFBox 渲染首页），
 *       图片用 ImageIO 读取后居中裁剪；完全不依赖外部服务。</li>
 *   <li><b>Office（doc/docx/xls/xlsx/ppt/pptx）</b>：先尝试本机 LibreOffice headless 转 PDF，
 *       再尝试内网 LibreOffice 容器（oa-docker 的 libreoffice-converter，生产形态），
 *       成功则用 PDFBox 渲染第一页；两者都没有时，再尝试 OnlyOffice DS 转 PDF。
 *       都不可用则该级返回 null，继续降级。</li>
 *   <li><b>纯 Java 文字封面</b>：用 POI 读文档前几行文字，Java2D 画一张文档风格封面。
 *       这一级永远可用，保证「不管 OnlyOffice 有没有启动都能出封面」。</li>
 * </ol>
 * </p>
 *
 * <p>约定：所有对外入口都是异步且吞异常——封面只是展示增强，绝不允许影响上传主流程。</p>
 *
 * @author chenweihua
 * @since 2026-11-14
 */
@Slf4j
@Service
public class FeFileCoverService {

    /** 卡片缩略图尺寸，与前端 aspect-[3/4] 卡片一致 */
    private static final int COVER_WIDTH = 190;
    private static final int COVER_HEIGHT = 229;
    /** 单张封面体积上限：30KB */
    private static final int MAX_COVER_BYTES = 30 * 1024;
    /** 封面在 filemanager 模块下的相对目录前缀 */
    private static final String COVER_DIR_PREFIX = "filemanager/covers/";
    /** LibreOffice 单次转换超时（毫秒） */
    private static final long LIBRE_OFFICE_TIMEOUT_MS = 90_000L;
    /**
     * 20261114-chenweihua：同时只允许 2 个 LibreOffice 进程。
     * soffice 单实例内存占用不小，批量补封面/并发上传时如果不限流，很容易把服务器拖慢或让转换互相踩踏。
     */
    private static final Semaphore LIBRE_OFFICE_SEMAPHORE = new Semaphore(2);
    /** 等待转换名额的时间：等不到就跳过本机转换，直接降级到 OnlyOffice / 文字封面，不阻塞上传 */
    private static final long LIBRE_OFFICE_ACQUIRE_MS = 150_000L;

    private static final Set<String> IMAGE_EXTS = Set.of("jpg", "jpeg", "png", "bmp", "gif", "webp");
    private static final Set<String> OFFICE_EXTS = Set.of("doc", "docx", "xls", "xlsx", "ppt", "pptx");
    /** 支持生成文字封面的类型（含纯文本，读不到内容时只画标题） */
    private static final Set<String> TEXT_COVER_EXTS = Set.of("doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md");

    private static final DateTimeFormatter MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    /** LibreOffice 可执行文件候选：服务器上装没装、装在哪都能覆盖 */
    private static final List<String> SOFFICE_CANDIDATES = List.of(
            "C:\\Program Files\\LibreOffice\\program\\soffice.exe",
            "C:\\Program Files (x86)\\LibreOffice\\program\\soffice.exe",
            "/usr/bin/soffice",
            "/usr/lib/libreoffice/program/soffice",
            "/opt/libreoffice/program/soffice"
    );

    private final FileManagerRepository fileManagerRepository;
    private final FileStorage fileStorage;
    private final FePdfCoverService pdfCoverService;
    private final OfficeConversionService officeConversionService;
    private final OfficeDocumentFileService officeDocumentFileService;
    private final OnlyOfficeProperties onlyOfficeProperties;
    private final FeLibreOfficeConverterClient libreOfficeConverterClient;

    public FeFileCoverService(FileManagerRepository fileManagerRepository,
                              FileStorage fileStorage,
                              FePdfCoverService pdfCoverService,
                              OfficeConversionService officeConversionService,
                              OfficeDocumentFileService officeDocumentFileService,
                              OnlyOfficeProperties onlyOfficeProperties,
                              FeLibreOfficeConverterClient libreOfficeConverterClient) {
        this.fileManagerRepository = fileManagerRepository;
        this.fileStorage = fileStorage;
        this.pdfCoverService = pdfCoverService;
        this.officeConversionService = officeConversionService;
        this.officeDocumentFileService = officeDocumentFileService;
        this.onlyOfficeProperties = onlyOfficeProperties;
        this.libreOfficeConverterClient = libreOfficeConverterClient;
    }

    /**
     * 20261114-chenweihua：上传完成后的异步封面入口。
     *
     * <p>不抛异常、不阻塞上传线程；失败只记 warn，前端继续显示占位图。</p>
     */
    @Async
    public void generateCoverAsync(Long fileId) {
        try {
            generateCover(fileId);
        } catch (Exception e) {
            log.warn("生成文件封面失败: fileId={}", fileId, e);
        }
    }

    /**
     * 20261114-chenweihua：存量补生成入口（一次性批量任务）。
     *
     * <p>按 id 顺序分页扫描 fe_file_manager，对支持的文档类型逐个生成封面；
     * 已生成过的文件会被覆盖（幂等），重复触发只会多消耗一点时间，不会产生脏数据。</p>
     */
    @Async
    public void backfillCoversAsync() {
        int offset = 0;
        int batchSize = 200;
        int success = 0;
        while (true) {
            List<Map<String, Object>> batch = fileManagerRepository.selectFilesBatch(offset, batchSize);
            if (batch == null || batch.isEmpty()) {
                break;
            }
            for (Map<String, Object> row : batch) {
                Object idObj = row.get("id");
                Object typeObj = row.get("fileType");
                Object nameObj = row.get("fileName");
                if (!(idObj instanceof Number idNumber)) {
                    continue;
                }
                if (!isCoverSupported(String.valueOf(typeObj), String.valueOf(nameObj))) {
                    continue;
                }
                try {
                    generateCover(idNumber.longValue());
                    success++;
                } catch (Exception e) {
                    log.warn("补生成封面失败: fileId={}", idNumber, e);
                }
            }
            offset += batchSize;
        }
        log.info("存量封面补生成完成: 成功 {} 个", success);
    }

    /** 按文件记录生成封面（同步执行，调用方负责包裹异常） */
    public void generateCover(Long fileId) {
        Optional<FileLibrary> optional = fileManagerRepository.findById(fileId);
        if (optional.isEmpty()) {
            return;
        }
        FileLibrary file = optional.get();
        String ext = resolveExtension(file.getFileName(), file.getFileSuffix());
        if (!isCoverExt(ext)) {
            return;
        }

        // PDF：已有服务用 PDFBox 渲染首页，直接复用（它会自己更新 cover_url）
        if ("pdf".equals(ext)) {
            pdfCoverService.generateCover(fileId, COVER_WIDTH, COVER_HEIGHT, 0.85f, 72);
            return;
        }

        String physicalPath = fileStorage.resolvePhysicalPath(file.getFilePath(), file.getFileHref());
        BufferedImage image = null;
        if (IMAGE_EXTS.contains(ext) && physicalPath != null) {
            image = readImage(physicalPath);
        }
        if (image == null && OFFICE_EXTS.contains(ext) && physicalPath != null) {
            image = renderOfficeFirstPage(fileId, physicalPath);
        }
        if (image == null) {
            // 三级兜底：读文字画封面，保证离线也有图
            image = renderTextCover(file.getFileName(), extractTextLines(ext, physicalPath));
        }
        if (image == null) {
            return;
        }

        byte[] jpeg = compressToLimit(image);
        if (jpeg == null) {
            return;
        }

        String month = LocalDate.now().format(MONTH_FORMATTER);
        String relativePath = COVER_DIR_PREFIX + month + "/" + fileId + ".jpg";
        String fullPath = fileStorage.join(fileStorage.basePath(), relativePath);
        fileStorage.writeBytes(jpeg, fullPath);

        file.setCover("/" + relativePath);
        file.setUpdateTime(LocalDateTime.now());
        fileManagerRepository.update(file);
        log.info("文件封面生成成功: fileId={}, size={}KB, cover={}",
                fileId, jpeg.length / 1024, file.getCover());
    }

    /**
     * 20261114-chenweihua：Office 文档取首页图。
     *
     * <p>顺序：本机 LibreOffice（若装了）→ 内网 LibreOffice 容器（生产形态）→ OnlyOffice
     * （需要 DS 在线）。三者都不可用返回 null，由调用方降级到文字封面。</p>
     */
    private BufferedImage renderOfficeFirstPage(Long fileId, String physicalPath) {
        File source = new File(physicalPath);
        BufferedImage image = renderViaLibreOffice(source);
        if (image == null) {
            image = renderViaLibreOfficeContainer(source);
        }
        if (image != null) {
            return image;
        }
        return renderViaOnlyOffice(fileId);
    }

    /** 内网 LibreOffice 容器转 PDF → PDFBox 渲染第一页；未部署 / 失败都返回 null */
    private BufferedImage renderViaLibreOfficeContainer(File source) {
        byte[] pdfBytes = libreOfficeConverterClient.convertToPdf(source);
        if (pdfBytes == null || pdfBytes.length == 0) {
            return null;
        }
        try {
            return renderPdfFirstPage(pdfBytes);
        } catch (Exception e) {
            log.debug("解析容器返回的 PDF 失败: {}", source.getName(), e);
            return null;
        }
    }

    /** LibreOffice headless 转 PDF → PDFBox 渲染第一页；没装 / 超时 / 失败都返回 null */
    private BufferedImage renderViaLibreOffice(File source) {
        String soffice = resolveSoffice();
        if (soffice == null) {
            return null;
        }
        Path outDir = null;
        Path profileDir = null;
        boolean acquired = false;
        try {
            // 拿不到转换名额就不排队了：直接降级，保证上传/补封面任务不会堆死在这里
            acquired = LIBRE_OFFICE_SEMAPHORE.tryAcquire(LIBRE_OFFICE_ACQUIRE_MS, TimeUnit.MILLISECONDS);
            if (!acquired) {
                log.warn("LibreOffice 转换排队超时，跳过本机转换: {}", source.getName());
                return null;
            }
            outDir = Files.createTempDirectory("oa-cover-out-");
            profileDir = Files.createTempDirectory("oa-cover-profile-");
            List<String> command = List.of(
                    soffice,
                    "--headless",
                    "--norestore",
                    "--nologo",
                    // 并发转换必须用独立用户配置目录，否则第二个进程会直接退出
                    "-env:UserInstallation=" + profileDir.toUri(),
                    "--convert-to", "pdf",
                    "--outdir", outDir.toString(),
                    source.getAbsolutePath()
            );
            // 输出直接丢弃：不读 stdout 时如果 soffice 输出较多，管道写满会把进程卡死
            Process process = new ProcessBuilder(command)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!process.waitFor(LIBRE_OFFICE_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                log.warn("LibreOffice 转换超时: {}", source.getName());
                return null;
            }
            File pdf = findPdf(outDir);
            return pdf == null ? null : renderPdfFirstPage(pdf);
        } catch (Exception e) {
            log.debug("LibreOffice 生成封面失败: {}", source.getName(), e);
            return null;
        } finally {
            if (acquired) {
                LIBRE_OFFICE_SEMAPHORE.release();
            }
            cleanUpQuietly(outDir);
            cleanUpQuietly(profileDir);
        }
    }

    /** OnlyOffice 转 PDF → PDFBox 渲染第一页；DS 未启用 / 不可达都返回 null */
    private BufferedImage renderViaOnlyOffice(Long fileId) {
        if (onlyOfficeProperties == null || !onlyOfficeProperties.isEnabled()) {
            return null;
        }
        try {
            // 走带签名的回源地址，DS 才能拉到文件；基础地址未配置时返回 null
            String fileUrl = officeDocumentFileService.buildDocumentUrl(fileId);
            if (fileUrl == null) {
                return null;
            }
            ConversionResultDTO result = officeConversionService.convertToPdf(fileUrl);
            if (result == null || result.getTaskId() == null) {
                return null;
            }
            byte[] pdfBytes = officeConversionService.downloadConvertedFile(result.getTaskId());
            return pdfBytes == null || pdfBytes.length == 0 ? null : renderPdfFirstPage(pdfBytes);
        } catch (Exception e) {
            log.debug("OnlyOffice 生成封面失败: fileId={}", fileId, e);
            return null;
        }
    }

    /** PDFBox 渲染 PDF 第一页（72 DPI 足够 190x229 的卡片） */
    private BufferedImage renderPdfFirstPage(File pdfFile) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            return renderPdfFirstPage(document);
        }
    }

    private BufferedImage renderPdfFirstPage(byte[] pdfBytes) throws Exception {
        try (PDDocument document = Loader.loadPDF(pdfBytes)) {
            return renderPdfFirstPage(document);
        }
    }

    private BufferedImage renderPdfFirstPage(PDDocument document) throws Exception {
        if (document.getNumberOfPages() == 0) {
            return null;
        }
        BufferedImage page = new PDFRenderer(document).renderImageWithDPI(0, 72);
        return page == null ? null : cropToCover(page);
    }

    /** 本地读取图片（webp 可能不被 ImageIO 支持，返回 null 交给下一级兜底） */
    private BufferedImage readImage(String physicalPath) {
        try {
            BufferedImage image = ImageIO.read(new File(physicalPath));
            return image == null ? null : cropToCover(image);
        } catch (Exception e) {
            log.debug("读取图片封面失败: {}", physicalPath, e);
            return null;
        }
    }

    /**
     * 20261114-chenweihua：把任意比例的首页图裁成 190x229（等比放大铺满后居中裁剪）。
     *
     * <p>直接拉伸会让表格/文字变形，所以按卡片比例裁剪，和 PDFBox 封面的视觉口径一致。</p>
     */
    private BufferedImage cropToCover(BufferedImage source) {
        double scale = Math.max((double) COVER_WIDTH / source.getWidth(), (double) COVER_HEIGHT / source.getHeight());
        int scaledWidth = (int) Math.ceil(source.getWidth() * scale);
        int scaledHeight = (int) Math.ceil(source.getHeight() * scale);

        BufferedImage output = new BufferedImage(COVER_WIDTH, COVER_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, COVER_WIDTH, COVER_HEIGHT);
        int x = (COVER_WIDTH - scaledWidth) / 2;
        int y = (COVER_HEIGHT - scaledHeight) / 2;
        g.drawImage(source, x, y, scaledWidth, scaledHeight, null);
        g.dispose();
        return output;
    }

    /**
     * 20261114-chenweihua：纯 Java 文字封面（最后一级兜底）。
     *
     * <p>用 POI 读到的前几行文字画一张「文档页」：标题加粗、正文灰色小字。
     * 这一步不依赖任何外部进程，只要 JVM 能跑就一定出图。</p>
     */
    private BufferedImage renderTextCover(String fileName, List<String> lines) {
        BufferedImage image = new BufferedImage(COVER_WIDTH, COVER_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, COVER_WIDTH, COVER_HEIGHT);

        String title = stripExtension(fileName);
        if (title.isBlank()) {
            title = "文档";
        }
        g.setColor(new Color(31, 35, 41));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
        FontMetrics titleMetrics = g.getFontMetrics();
        int left = 8;
        int maxWidth = COVER_WIDTH - left * 2;
        int y = 14;
        for (String titleLine : wrapText(title, titleMetrics, maxWidth, 2)) {
            g.drawString(titleLine, left, y);
            y += titleMetrics.getHeight();
        }

        y += 3;
        g.setColor(new Color(140, 146, 154));
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 5));
        FontMetrics bodyMetrics = g.getFontMetrics();
        int lineHeight = Math.max(5, bodyMetrics.getHeight());
        for (String line : lines) {
            if (y > COVER_HEIGHT - 12) {
                break;
            }
            g.drawString(ellipsize(line, bodyMetrics, maxWidth), left, y);
            y += lineHeight;
        }

        g.dispose();
        return image;
    }

    /** 读取文档前几行文字；旧格式（doc/xls/ppt）或读取失败时返回空列表，只画标题 */
    private List<String> extractTextLines(String ext, String physicalPath) {
        List<String> lines = new ArrayList<>();
        if (physicalPath == null || !TEXT_COVER_EXTS.contains(ext) || !OFFICE_EXTS.contains(ext)) {
            return lines;
        }
        try (InputStream in = fileStorage.open(physicalPath)) {
            byte[] bytes = in.readAllBytes();
            switch (ext) {
                case "docx" -> readDocxLines(bytes, lines);
                case "xlsx" -> readXlsxLines(bytes, lines);
                case "pptx" -> readPptxLines(bytes, lines);
                default -> log.debug("旧版 Office 格式不解析文字: {}", ext);
            }
        } catch (Exception e) {
            log.debug("读取文档文字失败: {}", physicalPath, e);
        }
        return lines;
    }

    private void readDocxLines(byte[] bytes, List<String> lines) throws Exception {
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                String text = paragraph.getText();
                if (text != null && !text.isBlank()) {
                    lines.add(text.trim());
                }
                if (lines.size() >= 14) {
                    break;
                }
            }
        }
    }

    private void readXlsxLines(byte[] bytes, List<String> lines) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getNumberOfSheets() > 0 ? workbook.getSheetAt(0) : null;
            if (sheet == null) {
                return;
            }
            DataFormatter formatter = new DataFormatter();
            for (Row row : sheet) {
                StringBuilder line = new StringBuilder();
                for (Cell cell : row) {
                    String value = formatter.formatCellValue(cell);
                    if (value != null && !value.isBlank()) {
                        if (!line.isEmpty()) {
                            line.append("  ");
                        }
                        line.append(value.trim());
                    }
                }
                if (!line.isEmpty()) {
                    lines.add(line.toString());
                }
                if (lines.size() >= 14) {
                    break;
                }
            }
        }
    }

    private void readPptxLines(byte[] bytes, List<String> lines) throws Exception {
        try (XMLSlideShow slideShow = new XMLSlideShow(new ByteArrayInputStream(bytes))) {
            for (XSLFSlide slide : slideShow.getSlides()) {
                for (XSLFShape shape : slide.getShapes()) {
                    if (shape instanceof XSLFTextShape textShape) {
                        String text = textShape.getText();
                        if (text != null && !text.isBlank()) {
                            lines.add(text.trim().replaceAll("\\s+", " "));
                        }
                    }
                }
                if (!lines.isEmpty()) {
                    break;
                }
            }
        }
    }

    /** 按最大宽度折行，最多取 maxLines 行（标题最多两行） */
    private List<String> wrapText(String text, FontMetrics metrics, int maxWidth, int maxLines) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (char ch : text.toCharArray()) {
            String candidate = current + String.valueOf(ch);
            if (metrics.stringWidth(candidate) > maxWidth && !current.isEmpty()) {
                result.add(current.toString());
                current = new StringBuilder();
                if (result.size() >= maxLines) {
                    return result;
                }
            }
            current.append(ch);
        }
        if (!current.isEmpty() && result.size() < maxLines) {
            result.add(current.toString());
        }
        return result;
    }

    /** 超宽截断并补省略号 */
    private String ellipsize(String text, FontMetrics metrics, int maxWidth) {
        if (text == null) {
            return "";
        }
        if (metrics.stringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && metrics.stringWidth(text.substring(0, end) + ellipsis) > maxWidth) {
            end--;
        }
        return text.substring(0, Math.max(0, end)) + ellipsis;
    }

    /** 反复降质量压缩，仍超限再缩小尺寸，确保 ≤30KB */
    private byte[] compressToLimit(BufferedImage image) {
        try {
            BufferedImage current = image;
            float quality = 0.85f;
            byte[] data = toJpeg(current, quality);
            while (data.length > MAX_COVER_BYTES && quality > 0.2f) {
                quality -= 0.1f;
                data = toJpeg(current, quality);
            }
            if (data.length > MAX_COVER_BYTES) {
                current = scaleDown(current, 2.0 / 3.0);
                data = toJpeg(current, 0.7f);
            }
            return data;
        } catch (Exception e) {
            log.warn("封面压缩失败", e);
            return null;
        }
    }

    private BufferedImage scaleDown(BufferedImage source, double factor) {
        int width = Math.max(1, (int) Math.round(source.getWidth() * factor));
        int height = Math.max(1, (int) Math.round(source.getHeight() * factor));
        BufferedImage output = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = output.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return output;
    }

    private byte[] toJpeg(BufferedImage image, float quality) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpg");
        if (!writers.hasNext()) {
            throw new IllegalStateException("JVM 未提供 JPEG 编码器");
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(Math.max(0.1f, quality));
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    /**
     * 20261114-chenweihua：找到本机可用的 soffice。
     *
     * <p>查找顺序：JVM 参数 {@code -Dflowengine.file.cover.soffice=...} →
     * 环境变量 {@code SOFFICE_PATH} → 各平台标准安装路径。都没装返回 null，
     * 随后自动降级到 OnlyOffice / 文字封面，不会因为没装软件而报错。</p>
     */
    private String resolveSoffice() {
        String configured = System.getProperty("flowengine.file.cover.soffice");
        if (configured == null || configured.isBlank()) {
            configured = System.getenv("SOFFICE_PATH");
        }
        if (configured != null && !configured.isBlank() && Files.isExecutable(Path.of(configured.trim()))) {
            return configured.trim();
        }
        for (String candidate : SOFFICE_CANDIDATES) {
            if (Files.isExecutable(Path.of(candidate))) {
                return candidate;
            }
        }
        return null;
    }

    private File findPdf(Path dir) {
        File[] files = dir.toFile().listFiles();
        if (files == null) {
            return null;
        }
        for (File file : files) {
            if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                return file;
            }
        }
        return null;
    }

    /** 递归删除临时目录（LibreOffice 转换产物与用户配置目录） */
    private void cleanUpQuietly(Path dir) {
        if (dir == null) {
            return;
        }
        try (var stream = Files.walk(dir)) {
            stream.sorted((a, b) -> b.toString().compareTo(a.toString())).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (Exception ignored) {
                    // 临时目录清理失败不影响业务
                }
            });
        } catch (Exception ignored) {
            // 同上
        }
    }

    private boolean isCoverSupported(String fileType, String fileName) {
        String type = String.valueOf(fileType).toLowerCase(Locale.ROOT);
        if ("folder".equals(type) || "dir".equals(type)) {
            return false;
        }
        return isCoverExt(resolveExtension(fileName, null));
    }

    private boolean isCoverExt(String ext) {
        return "pdf".equals(ext) || IMAGE_EXTS.contains(ext) || TEXT_COVER_EXTS.contains(ext);
    }

    private String resolveExtension(String fileName, String fileSuffix) {
        String suffix = fileSuffix == null ? "" : fileSuffix.trim().toLowerCase(Locale.ROOT);
        if (suffix.startsWith(".")) {
            suffix = suffix.substring(1);
        }
        if (!suffix.isBlank()) {
            return suffix;
        }
        String name = fileName == null ? "" : fileName.trim();
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            return "";
        }
        String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
        // 扩展名后面可能还挂着他人的重名后缀，如「请假单.docx (流程模板副本)」：
        // 只取扩展名字符串开头连续的 ASCII 字母数字，否则这类文件会被判成不支持封面而永久跳过。
        int end = 0;
        while (end < ext.length()) {
            char c = ext.charAt(end);
            boolean asciiAlnum = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
            if (!asciiAlnum) {
                break;
            }
            end++;
        }
        return ext.substring(0, end);
    }

    private String stripExtension(String fileName) {
        String name = fileName == null ? "" : fileName.trim();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
