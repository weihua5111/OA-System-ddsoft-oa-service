package org.flowengine.filemanager.application.filemanager.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.preview.FilePreviewService;
import org.flowengine.filemanager.application.filemanager.preview.KkFileViewService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFilePreviewCacheMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFilePreviewCachePO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;

/**
 * 20260401-文件预览服务
 * 实现：图片预览、PDF预览、缩略图生成、预览缓存
 * 对应oa-jees…系统：FilePreviewService
 * 20260910-陈伟华：集成新的FilePreviewService，实现后端预览>前端预览>下载的兜底逻辑
 */
@Slf4j
@Service
public class FeFilePreviewService {
    
    private final FeFilePreviewCacheMapper cacheMapper;
    private final FilePreviewService filePreviewService;
    private final FileManagerRepository fileManagerRepository;
    private final KkFileViewService kkFileViewService;
    private final FeFileManagerMapper fileManagerMapper;
    /** 20261005-chenweihua：文件存储端口，用于读取源文件字节（哈希/缩略图源） */
    private final FileStorage fileStorage;

    /** 预览缓存目录 */
    @Value("${flowengine.preview.cache-dir:/tmp/flowengine/preview}")
    private String cacheDir;

    /**
     * 20261017-安全整改（F-06）：密钥不在代码里给默认值，改为由配置提供。
     * 20261018-修复启动失败：原先这里是空默认值 + @PostConstruct 抛 IllegalStateException，
     * 但 application*.yml 三个 profile 都没配这个键 ⇒ 缺配置直接启动失败，
     * 而报错栈指向 fileManagerScheduledTask 的依赖注入，与真实原因（少一个配置项）完全对不上号。
     * 现在 application.yml 已给本地兜底默认值，profile 可覆盖，环境变量优先。
     * 正式部署建议用 FLOWENGINE_PREVIEW_TOKEN_SECRET 注入强随机值（openssl rand -hex 32）。
     *
     * <p>20261019-安全加固（SEC-06-01）：<b>订正上方注释里一处不成立的描述</b>。
     * 原注释称「缺密钥最多让预览校验一直失败退回下载分支」——那只在配置为<b>空值</b>时成立，
     * 而此处兜底值非空，`verifySign` / `getPreviewFile` 里的 `isBlank` 分支<b>永远不会触发</b>。
     * 实际情况是：兜底值是一个<b>写在源码里、人人可读</b>的固定字符串，
     * 任何拿到本仓库的人都能用它 HMAC 出任意 fileId 的合法预览/下载签名。
     *
     * <p>因此本类的真实风险不是「默认值弱」，而是「用了默认值却没有任何人知道」。
     * 按 F 节口径，<b>不强制</b>改默认值（保持开箱即用），改为在 {@link #warnIfUsingPublicFallbackSecret()}
     * 启动时显式告警，把风险如实写进日志，由部署方自行决定是否注入强随机值。
     */
    @Value("${flowengine.preview.token-secret:flowengine-preview-local-dev-only}")
    private String previewTokenSecret;

    /**
     * 兜底密钥的字面量。仅用于「判断当前是否仍在用公开默认值」，不参与任何签名计算之外的逻辑。
     */
    private static final String PUBLIC_FALLBACK_SECRET = "flowengine-preview-local-dev-only";

    /**
     * 20261019-安全加固（SEC-06-01）：启动时若仍在用源码里的公开兜底密钥，打醒目 WARN。
     *
     * <p>为什么必须告警：这个密钥直接参与 HMAC 签名与验签（见 {@link #generatePreviewToken} /
     * {@link #getPreviewFile}），是**已确认被鉴权链路消费**的凭据，不是摆设。
     * 兜底值是仓库里的公开常量 ⇒ 能读到源码就能伪造任意 fileId 的合法签名，
     * 从而以「免登录下载」路径取到本应受控的文件。
     *
     * <p>这里刻意<b>不抛异常、不拒绝启动</b>：预览/下载签名只是同域文件访问的一道附加校验，
     * 为此让整个应用起不来不划算（这与 20261018 那次「空值 + fail-fast」的教训一致）。
     */
    @PostConstruct
    public void warnIfUsingPublicFallbackSecret() {
        if (PUBLIC_FALLBACK_SECRET.equals(previewTokenSecret)) {
            log.warn("""
                    [SEC-06-01] flowengine.preview.token-secret 仍在使用源码内的公开兜底值。
                      该密钥直接参与预览/下载链接的 HMAC 签名，任何能读取本仓库的人都可据此伪造
                      任意 fileId 的合法签名，从而走免登录下载路径取到受控文件。
                      处置：部署时注入强随机值，例如
                        export FLOWENGINE_PREVIEW_TOKEN_SECRET=$(openssl rand -hex 32)
                      本应用不会强制要求该配置 —— 是否更换由部署方决定。""");
        }
    }

    public FeFilePreviewService(FeFilePreviewCacheMapper cacheMapper,
                                FilePreviewService filePreviewService,
                                FileManagerRepository fileManagerRepository,
                                KkFileViewService kkFileViewService,
                                FeFileManagerMapper fileManagerMapper,
                                FileStorage fileStorage) {
        this.cacheMapper = cacheMapper;
        this.filePreviewService = filePreviewService;
        this.fileManagerRepository = fileManagerRepository;
        this.kkFileViewService = kkFileViewService;
        this.fileManagerMapper = fileManagerMapper;
        this.fileStorage = fileStorage;
    }

    /** 缩略图最大宽度 */
    private static final int THUMBNAIL_MAX_WIDTH = 200;
    /** 缩略图最大高度 */
    private static final int THUMBNAIL_MAX_HEIGHT = 150;
    /** PDF预览最大页数 */
    private static final int PDF_PREVIEW_MAX_PAGES = 5;

    /**
     * 20260401-生成文件预览
     * @param filePath 文件物理路径
     * @param fileType 文件类型
     * @param fileSuffix 文件后缀
     * @return 预览结果
     */
    public PreviewResult generatePreview(String filePath, String fileType, String fileSuffix) {
        if (filePath == null || !fileStorage.exists(filePath)) {
            return PreviewResult.fail("文件不存在");
        }

        try {
            return switch (fileType.toLowerCase()) {
                case "image" -> generateImagePreview(filePath, fileSuffix);
                case "pdf" -> generatePdfPreview(filePath);
                case "word", "excel", "ppt" -> generateOfficePreview(filePath, fileSuffix);
                default -> PreviewResult.fail("不支持预览的类型: " + fileType);
            };
        } catch (Exception e) {
            log.error("生成预览失败: filePath={}, fileType={}", filePath, fileType, e);
            return PreviewResult.fail("预览生成失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成图片预览
     */
    private PreviewResult generateImagePreview(String filePath, String fileSuffix) {
        try {
            // 检查缓存
            FeFilePreviewCachePO cache = getPreviewCache(filePath, fileSuffix, null);
            if (cache != null) {
                return PreviewResult.success(cache.getCachePath(), "image");
            }

            // 生成缩略图
            String thumbnailPath = generateThumbnail(filePath, fileSuffix);
            if (thumbnailPath == null) {
                return PreviewResult.fail("缩略图生成失败");
            }

            return PreviewResult.success(thumbnailPath, "image");
        } catch (Exception e) {
            log.error("生成图片预览失败: {}", filePath, e);
            return PreviewResult.fail("图片预览失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成PDF预览
     */
    private PreviewResult generatePdfPreview(String filePath) {
        try {
            // 检查缓存
            FeFilePreviewCachePO cache = getPreviewCache(filePath, "pdf", null);
            if (cache != null) {
                return PreviewResult.success(cache.getCachePath(), "pdf");
            }

            // PDF直接返回文件路径
            return PreviewResult.success(filePath, "pdf");
        } catch (Exception e) {
            log.error("生成PDF预览失败: {}", filePath, e);
            return PreviewResult.fail("PDF预览失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成Office文件预览
     * 开发时间：2026-09-10
     * 作者：chenweihua
     * 说明：通过 kkFileView 生成预览地址
     */
    private PreviewResult generateOfficePreview(String filePath, String fileSuffix) {
        try {
            String previewPath = convertOfficeToPdf(filePath, fileSuffix);
            if (previewPath == null) {
                return PreviewResult.fail("Office文件预览转换失败");
            }
            return PreviewResult.success(previewPath, "pdf");
        } catch (Exception e) {
            log.error("生成Office预览失败: {}", filePath, e);
            return PreviewResult.fail("Office预览失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-生成缩略图
     * 20261005-陈伟华-P1：命中已存在缩略图直接复用，避免每次预览都重新缩放读图；
     *   缩略图在「上传后预热」与「列表缩略图端点」两处高频调用，须保证幂等且廉价。
     */
    public String generateThumbnail(String filePath, String fileSuffix) {
        try {
            String suffix = fileSuffix.toLowerCase();
            if (!isImageFile(suffix)) {
                return generateIconThumbnail(suffix);
            }

            // 缩略图目标路径固定，命中即复用（缓存目录按日期分桶）
            String thumbnailDir = cacheDir + "/thumbnail/" + getDatePath();
            Files.createDirectories(Paths.get(thumbnailDir));
            String thumbnailFile = thumbnailDir + "/" + generateFileName(filePath) + "_thumb.jpg";
            if (new File(thumbnailFile).exists()) {
                return thumbnailFile;
            }

            // 图片缩略图（源文件走存储端口读取）
            BufferedImage srcImage;
            try (InputStream srcIn = fileStorage.open(filePath)) {
                srcImage = ImageIO.read(srcIn);
            }
            if (srcImage == null) {
                return generateIconThumbnail(suffix);
            }

            int srcWidth = srcImage.getWidth();
            int srcHeight = srcImage.getHeight();

            // 计算缩放比例
            double scale = Math.min((double) THUMBNAIL_MAX_WIDTH / srcWidth, (double) THUMBNAIL_MAX_HEIGHT / srcHeight);
            if (scale >= 1) {
                return filePath; // 不需要缩放
            }

            int newWidth = (int) (srcWidth * scale);
            int newHeight = (int) (srcHeight * scale);

            BufferedImage thumbnail = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = thumbnail.createGraphics();
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.drawImage(srcImage.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH), 0, 0, null);
            g2d.dispose();

            // 保存缩略图
            ImageIO.write(thumbnail, "jpg", new File(thumbnailFile));

            return thumbnailFile;
        } catch (Exception e) {
            log.error("生成缩略图失败: {}", filePath, e);
            return null;
        }
    }

    /**
     * 20261005-陈伟华-P1：按 fileId 获取缩略图物理路径（列表缩略图端点使用）。
     * 图片生成/复用缩略图；非图片或不可见文件返回 null。不暴露源文件绝对路径。
     *
     * @return 缩略图物理路径；生成失败或文件不存在返回 null
     */
    public String getThumbnailPath(Long fileId) {
        if (fileId == null) {
            return null;
        }
        var fileOpt = fileManagerRepository.findById(fileId);
        if (fileOpt.isEmpty()) {
            return null;
        }
        FileLibrary fileLibrary = fileOpt.get();
        String suffix = fileLibrary.getFileSuffix();
        String filePath = fileLibrary.getFilePath();
        if (suffix == null || filePath == null || filePath.isEmpty()) {
            return null;
        }
        if (!isImageFile(suffix.toLowerCase())) {
            return null;
        }
        return generateThumbnail(filePath, suffix);
    }

    /**
     * 20260401-生成文件图标缩略图
     */
    private String generateIconThumbnail(String fileSuffix) {
        try {
            // 【2026-09-30 修复（chenweihua）】fileSuffix 来自外部预览参数，阻断路径分隔符/.. 注入逃逸 icon 缓存目录（Semgrep PATH_TRAVERSAL-IN）
            if (fileSuffix.contains("/") || fileSuffix.contains("\\") || fileSuffix.contains("..")) {
                throw new IllegalArgumentException("非法的文件后缀: " + fileSuffix);
            }
            String iconDir = cacheDir + "/icon/" + fileSuffix;
            Files.createDirectories(Paths.get(iconDir));
            String iconFile = iconDir + "/" + fileSuffix + ".png";
            File file = new File(iconFile);
            if (file.exists()) {
                return iconFile;
            }

            // 创建图标
            BufferedImage icon = new BufferedImage(THUMBNAIL_MAX_WIDTH, THUMBNAIL_MAX_HEIGHT, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = icon.createGraphics();
            g2d.setColor(new Color(240, 240, 240));
            g2d.fillRect(0, 0, THUMBNAIL_MAX_WIDTH, THUMBNAIL_MAX_HEIGHT);
            g2d.setColor(Color.DARK_GRAY);
            g2d.setFont(new Font("Arial", Font.BOLD, 24));
            String ext = fileSuffix.toUpperCase();
            if (ext.length() > 4) {
                ext = ext.substring(0, 4);
            }
            FontMetrics fm = g2d.getFontMetrics();
            int textWidth = fm.stringWidth(ext);
            g2d.drawString(ext, (THUMBNAIL_MAX_WIDTH - textWidth) / 2, THUMBNAIL_MAX_HEIGHT / 2 + 8);
            g2d.dispose();
            ImageIO.write(icon, "png", file);
            return iconFile;
        } catch (Exception e) {
            log.error("生成图标缩略图失败: suffix={}", fileSuffix, e);
            return null;
        }
    }

    /**
     * 20260401-Office文件转PDF
     */
    public String convertOfficeToPdf(String filePath, String fileSuffix) {
        try {
            String suffix = fileSuffix.toLowerCase();
            if (suffix.equals("pdf")) {
                return filePath;
            }

            // 检查缓存
            FeFilePreviewCachePO cache = getPreviewCache(filePath, suffix, null);
            if (cache != null) {
                return cache.getCachePath();
            }

            if (!kkFileViewService.isServiceAvailable()) {
                log.warn("kkFileView服务不可用，无法转换Office文件: {}", filePath);
                return null;
            }
            String previewUrl = kkFileViewService.generatePreviewUrl(filePath);
            if (previewUrl == null || previewUrl.isEmpty()) {
                log.warn("生成Office预览地址失败: {}", filePath);
                return null;
            }
            savePreviewCache(filePath, previewUrl, suffix, null);
            return previewUrl;
        } catch (Exception e) {
            log.error("Office转PDF失败: {}", filePath, e);
            return null;
        }
    }

    /**
     * 20260401-获取预览缓存
     */
    private FeFilePreviewCachePO getPreviewCache(String filePath, String fileSuffix, String pageRange) {
        try {
            String fileHash = calculateFileHash(filePath);
            return cacheMapper.selectByFileAndHash(filePath, fileHash);
        } catch (Exception e) {
            log.error("查询预览缓存失败: {}", filePath, e);
            return null;
        }
    }

    /**
     * 20260401-保存预览缓存
     */
    public void savePreviewCache(String filePath, String cachePath, String fileSuffix, String pageRange) {
        try {
            String fileHash = calculateFileHash(filePath);
            FeFilePreviewCachePO cache = new FeFilePreviewCachePO();
            // 开发时间：2026-09-11 作者：chenweihua — 按路径解析真实 fileId，避免写死 0
            Long fileId = resolveFileId(filePath);
            cache.setFileId(fileId != null ? fileId : 0L);
            cache.setSourceSuffix(fileSuffix);
            cache.setCachePath(cachePath);
            cache.setSourceHash(fileHash);
            cache.setPageRange(pageRange);
            cache.setHitCount(0);
            cache.setCreateTime(LocalDateTime.now());
            cacheMapper.insert(cache);
        } catch (Exception e) {
            log.error("保存预览缓存失败: {}", filePath, e);
        }
    }

    /**
     * 根据物理路径或 href 解析文件ID
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    private Long resolveFileId(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return null;
        }
        Long id = fileManagerMapper.selectIdByPathOrHref(filePath);
        if (id != null) {
            return id;
        }
        return fileManagerRepository.selectByFileHref(filePath)
                .map(FileLibrary::getId)
                .orElse(null);
    }

    /**
     * 计算文件内容哈希（流式，避免大文件全量读入内存）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     *
     * <p>安全加固：摘要算法由 MD5 换成 SHA-256。该哈希只用于判断文件内容是否变化
     * （预览缓存命中），不涉及抗碰撞安全诉求，但 JDK 的 SHA-256 在支持 SHA-NI 的
     * CPU 上有硬件加速，通常比 MD5 更快；换算法只会让存量缓存记录失配重建，无跨系统契约。
     */
    private String calculateFileHash(String filePath) {
        try {
            if (!fileStorage.exists(filePath)) {
                return filePath;
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new BufferedInputStream(fileStorage.open(filePath))) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    md.update(buf, 0, n);
                }
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (Exception e) {
            log.error("计算文件哈希失败: {}", filePath, e);
            return filePath;
        }
    }

    /**
     * 20260401-获取文件MIME类型
     */
    public String getMimeType(String fileSuffix) {
        if (fileSuffix == null || fileSuffix.isEmpty()) {
            return "application/octet-stream";
        }
        return switch (fileSuffix.toLowerCase()) {
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            case "bmp" -> "image/bmp";
            case "webp" -> "image/webp";
            case "svg" -> "image/svg+xml";
            case "pdf" -> "application/pdf";
            case "doc", "docx" -> "application/msword";
            case "xls", "xlsx" -> "application/vnd.ms-excel";
            case "ppt", "pptx" -> "application/vnd.ms-powerpoint";
            case "txt" -> "text/plain";
            default -> "application/octet-stream";
        };
    }

    /**
     * 20260401-生成预览Token（用于安全访问）
     * @param fileId 文件ID
     * @param tokenSecret Token密钥
     * @return 预览Token
     */
    public String generatePreviewToken(Long fileId, String tokenSecret) {
        try {
            String secret = (tokenSecret == null || tokenSecret.isEmpty()) ? previewTokenSecret : tokenSecret;
            // 安全加固：预览 Token 改用 HMAC-SHA256。原写法是把密钥拼进摘要输入
            // （SHA256(fileId:secret)），属于自造 MAC 构造，存在拼接边界歧义；
            // HMAC 才是密钥参与签名的标准做法。签发与校验都在本类内，不涉及外部契约。
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(String.valueOf(fileId).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            log.error("生成预览Token失败: fileId={}", fileId, e);
            return null;
        }
    }

    /**
     * 20260401-获取预览文件路径（需要Token验证）
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public String getPreviewFile(Long fileId, String previewToken) {
        if (fileId == null || previewToken == null || previewToken.isEmpty()) {
            return null;
        }
        String expected = generatePreviewToken(fileId, previewTokenSecret);
        // 安全加固：改用常量时间比较，避免按字节短路泄露「前几位已匹配」的信息
        if (expected == null || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                previewToken.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8))) {
            log.warn("预览Token校验失败: fileId={}", fileId);
            return null;
        }
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return null;
        }
        FileLibrary fileLibrary = file.get();
        if (fileLibrary.getFilePath() != null && !fileLibrary.getFilePath().isEmpty()) {
            return fileLibrary.getFilePath();
        }
        return fileLibrary.getFileHref();
    }

    /**
     * 20260401-获取预览文件Content-Type
     * 开发时间：2026-09-10
     * 作者：chenweihua
     */
    public String getPreviewContentType(Long fileId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return "application/octet-stream";
        }
        String suffix = file.get().getFileSuffix();
        if (suffix == null || suffix.isEmpty()) {
            return "application/octet-stream";
        }
        return getMimeType(suffix);
    }

    /**
     * 20260910-获取文件预览URL（供Controller调用）
     * @param fileId 文件ID
     * @return 预览信息Map，包含url和type
     */
    public java.util.Map<String, Object> getPreviewUrl(Long fileId) {
        java.util.Map<String, Object> result = new java.util.HashMap<>();
        try {
            // 使用新的FilePreviewService获取预览信息
            FilePreviewService.PreviewResult previewResult = filePreviewService.getPreviewUrl(fileId);
            
            if (!previewResult.isSuccess()) {
                result.put("url", null);
                result.put("type", "unsupported");
                result.put("message", previewResult.getMessage());
                return result;
            }
            
            // 如果是fallback类型，返回前端预览配置
            if ("fallback".equals(previewResult.getType())) {
                FilePreviewService.FallbackConfig fallbackConfig = previewResult.getFallbackConfig();
                result.put("type", "fallback");
                result.put("fallbackConfig", convertFallbackConfigToMap(fallbackConfig));
                return result;
            }
            
            // 后端预览成功
            result.put("url", previewResult.getUrl());
            result.put("type", previewResult.getType());
            return result;
        } catch (Exception e) {
            log.error("获取预览URL失败: fileId={}", fileId, e);
            result.put("url", null);
            result.put("type", "unsupported");
            result.put("message", e.getMessage());
            return result;
        }
    }
    
    /**
     * 将FallbackConfig转换为Map
     */
    private java.util.Map<String, Object> convertFallbackConfigToMap(FilePreviewService.FallbackConfig config) {
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("mode", config.getMode());
        map.put("previewType", config.getPreviewType());
        map.put("options", config.getOptions());
        return map;
    }

    /**
     * 20260401-检查文件是否支持预览
     * @param fileId 文件ID
     * @return 是否支持预览
     */
    public boolean isPreviewSupported(Long fileId) {
        var file = fileManagerRepository.findById(fileId);
        if (file.isEmpty()) {
            return false;
        }
        String suffix = file.get().getFileSuffix();
        if (suffix == null || suffix.isEmpty()) {
            return false;
        }
        String lower = suffix.toLowerCase();
        if (isImageFile(lower) || "pdf".equals(lower)) {
            return true;
        }
        return switch (lower) {
            case "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt" -> true;
            default -> kkFileViewService.isPreviewSupported(lower);
        };
    }

    /**
     * 20260401-检查是否为图片文件
     */
    private boolean isImageFile(String suffix) {
        return switch (suffix.toLowerCase()) {
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> true;
            default -> false;
        };
    }

    /**
     * 20260401-获取日期路径
     */
    private String getDatePath() {
        return java.time.LocalDate.now().toString().replace("-", "/");
    }

    /**
     * 20260401-生成文件名
     */
    private String generateFileName(String filePath) {
        String name = Paths.get(filePath).getFileName().toString();
        int dotIndex = name.lastIndexOf('.');
        return dotIndex > 0 ? name.substring(0, dotIndex) : name;
    }

    /**
     * 20260401-清理过期缓存（别名方法，供定时任务调用）
     */
    public int cleanupExpiredCache() {
        try {
            int count = cacheMapper.deleteExpired();

            File cacheDirFile = new File(cacheDir);
            LocalDateTime expireTime = LocalDateTime.now().minusDays(7);
            if (cacheDirFile.exists()) {
                cleanDirectory(cacheDirFile, expireTime);
            }

            log.info("清理过期预览缓存: {}条", count);
            return count;
        } catch (Exception e) {
            log.error("清理过期缓存失败", e);
            return 0;
        }
    }

    /**
     * 20260401-清理过期缓存
     */
    public void cleanExpiredCache() {
        try {
            cacheMapper.deleteExpired();

            // 清理缓存目录中的过期文件
            File cacheDirFile = new File(cacheDir);
            LocalDateTime expireTime = LocalDateTime.now().minusDays(7);
            if (cacheDirFile.exists()) {
                cleanDirectory(cacheDirFile, expireTime);
            }
        } catch (Exception e) {
            log.error("清理过期缓存失败", e);
        }
    }

    /**
     * 20260401-清理目录中的过期文件
     */
    private void cleanDirectory(File dir, LocalDateTime expireTime) {
        File[] files = dir.listFiles();
        if (files == null) return;

        for (File file : files) {
            if (file.isDirectory()) {
                cleanDirectory(file, expireTime);
                if (file.lastModified() < System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000) {
                    file.delete();
                }
            } else if (file.lastModified() < System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000) {
                file.delete();
            }
        }
    }

    /**
     * 20260401-预览结果
     */
    public static class PreviewResult {
        private boolean success;
        private String path;
        private String type;
        private String message;

        public static PreviewResult success(String path, String type) {
            PreviewResult result = new PreviewResult();
            result.success = true;
            result.path = path;
            result.type = type;
            return result;
        }

        public static PreviewResult fail(String message) {
            PreviewResult result = new PreviewResult();
            result.success = false;
            result.message = message;
            return result;
        }

        public boolean isSuccess() { return success; }
        public String getPath() { return path; }
        public String getType() { return type; }
        public String getMessage() { return message; }
    }
}
