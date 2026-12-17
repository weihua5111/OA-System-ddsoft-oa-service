package org.flowengine.common.core.utils;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 文件存储路径工具类
 * 统一管理文件上传存储路径，按模块+年月分类
 *
 * 存储结构: {basePath}/{module}/{yyyy-MM}/
 * 示例: D:/uploads/workflow/2026-06/xxx.png
 */
@Component
public class FileStorageUtils {

    private static String basePath;

    /**
     * 文件存储模块常量
     * 对应项目目录结构，按模块名存储文件
     */
    // ==================== 业务模块 ====================
    public static final String MODULE_FILEMANAGER = "filemanager";  // 文件管理器
    public static final String MODULE_WORKFLOW = "workflow";        // 工作流
    public static final String MODULE_AVATAR = "avatar";            // 头像/图标
    public static final String MODULE_PDF = "pdf";                  // PDF封面
    public static final String MODULE_CAROUSEL = "carousel";        // 轮播图
    public static final String MODULE_IM = "im";                    // 即时通讯
    public static final String MODULE_FORM = "form";                // 表单
    public static final String MODULE_ONLINEFORM = "onlineform";    // 在线表单
    public static final String MODULE_COMMUNITY = "community";      // 社区
    public static final String MODULE_PERSONNEL = "personnel";      // 人员
    public static final String MODULE_APP = "app";                  // 应用
    public static final String MODULE_WIKI = "wiki";                // 知识库
    public static final String MODULE_MEETING = "meeting";          // 会议
    public static final String MODULE_OAPROJECT = "oaproject";      // OA项目
    public static final String MODULE_EBOOK = "ebook";              // 电子书
    public static final String MODULE_NEWSCOLLECT = "newscollect";  // 新闻采集
    public static final String MODULE_QUESTIONNAIRE = "questionnaire"; // 问卷
    public static final String MODULE_VOTE = "vote";                // 投票
    public static final String MODULE_HOME = "home";                // 首页
    public static final String MODULE_PANEL = "panel";              // 面板
    public static final String MODULE_REPORT = "report";            // 报表
    public static final String MODULE_LIBRARY = "library";          // 知识库/文档库
    public static final String MODULE_ATTENDANCE = "attendance";    // 考勤
    public static final String MODULE_CMS = "cms";                  // CMS内容管理
    public static final String MODULE_NOTE = "note";                // 笔记
    // 合同附件目录，前端上传时固定传 direName=contract
    public static final String MODULE_CONTRACT = "contract";         // 合同附件
    // CRM 附件目录（任务详情相关附件等），前端上传时固定传 direName=crm
    public static final String MODULE_CRM = "crm";                   // CRM附件

    // ==================== 通用模块 ====================
    public static final String MODULE_COMMON = "common";            // 通用/其他（未匹配到模块时使用）

    /**
     * 模块白名单：上传时 {@code module}/{@code type}/{@code direName} 只允许落在这些目录下。
     *
     * <p>：此前 {@code FlowEngineFileUploadUtils} 与
     * {@code AdminFileUploadController} 各维护一份白名单，前者缺 contract/crm、把新闻采集写成
     * news，后者缺 contract/crm/newscollect —— 同一个 {@code type} 参数在不同上传入口
     * 结果不同。这里收敛成唯一一份，任何上传入口都从这里取。</p>
     */
    private static final Set<String> ALLOWED_MODULES = Set.of(
            MODULE_FILEMANAGER, MODULE_WORKFLOW, MODULE_AVATAR, MODULE_PDF, MODULE_CAROUSEL, MODULE_IM,
            MODULE_FORM, MODULE_ONLINEFORM, MODULE_COMMUNITY, MODULE_PERSONNEL, MODULE_APP, MODULE_WIKI,
            MODULE_MEETING, MODULE_OAPROJECT, MODULE_EBOOK, MODULE_NEWSCOLLECT, MODULE_QUESTIONNAIRE,
            MODULE_VOTE, MODULE_HOME, MODULE_PANEL, MODULE_REPORT, MODULE_LIBRARY, MODULE_ATTENDANCE,
            MODULE_CMS, MODULE_NOTE, MODULE_CONTRACT, MODULE_CRM, MODULE_COMMON);

    /** 历史遗留的模块别名：老调用方传的标识，统一映射到现行目录，避免同一业务两套目录。 */
    private static final Map<String, String> MODULE_ALIASES = Map.of(
            "news", MODULE_NEWSCOLLECT);

    /**
     * 日期格式器 - 年月
     */
    private static final DateTimeFormatter YEAR_MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    /**
     * 初始化基础存储路径。
     *
     * <p>解析优先级（高 → 低）：</p>
     * <ol>
     *   <li>显式配置 {@code file.upload.path}（推荐生产环境用环境变量 {@code FILE_UPLOAD_PATH} 注入）</li>
     *   <li>环境变量 {@code FLOWENGINE_FILE_ROOT}</li>
     *   <li>按操作系统选择的固定磁盘根目录（见 {@link #defaultRootByOs()}）</li>
     * </ol>
     *
     * <p><b>禁止</b>再使用 {@code ${user.dir}/uploads/} 这种依赖 JVM 启动目录的写法。
     * 因为 IDE 运行、jar 运行、CI 部署时 {@code user.dir} 各不相同，
     * 会导致上传文件散落到不同目录，访问时 404。</p>
     */
    @Value("${file.upload.path:${FLOWENGINE_FILE_ROOT:}}")
    public void setBasePath(String path) {
        if (path == null || path.isBlank()) {
            path = defaultRootByOs();
        }
        if (path.contains("user.dir")) {
            throw new IllegalStateException(
                "文件存储根路径不允许使用 user.dir，请改用固定绝对路径或环境变量 FLOWENGINE_FILE_ROOT");
        }
        // 统一分隔符为 /，避免 Windows/Unix 混用导致路径拼接异常
        path = path.replace('\\', '/');
        FileStorageUtils.basePath = path.endsWith("/") ? path : path + "/";
    }

    /**
     * 按操作系统选择固定磁盘根目录，保证不同系统都有稳定、统一的存储位置。
     *
     * <ul>
     *   <li>Windows：{@code D:/flowengine/uploads/}（多数服务器 D 盘为数据盘）</li>
     *   <li>Linux/Mac：{@code /opt/flowengine/uploads/}</li>
     * </ul>
     * 如需自定义，请通过环境变量 {@code FLOWENGINE_FILE_ROOT} 或配置 {@code file.upload.path} 覆盖。
     */
    private static String defaultRootByOs() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH);
        if (os.contains("win")) {
            return "D:/flowengine/uploads/";
        }
        return "/opt/flowengine/uploads/";
    }

    /**
     * 获取基础存储路径
     */
    public static String getBasePath() {
        return basePath;
    }

    /**
     * 根据模块获取存储路径（含年月子目录）
     *
     * @param module 模块名称，如: workflow, filemanager, avatar 等
     * @return 完整存储路径，如: D:/project/flowengine/uploads/workflow/2026-06/
     */
    public static String getStoragePath(String module) {
        // 安全加固（Semgrep PATH_TRAVERSAL_IN）：module 可能来自外部入参，
        // 先做片段白名单校验，阻断 ../ 或路径分隔符逃逸存储根目录。
        SecurityPathUtils.validateSegment(module, "module");
        String monthPath = LocalDate.now().format(YEAR_MONTH_FORMATTER);
        return basePath + module + "/" + monthPath + "/";
    }

    /**
     * 根据模块获取存储路径（指定年月）
     *
     * @param module 模块名称
     * @param yearMonth 年月，格式: yyyy-MM
     * @return 完整存储路径
     */
    public static String getStoragePath(String module, String yearMonth) {
        // 安全加固（Semgrep PATH_TRAVERSAL_IN）：module、yearMonth 均可来自外部入参
        SecurityPathUtils.validateSegment(module, "module");
        SecurityPathUtils.validateSegment(yearMonth, "yearMonth");
        return basePath + module + "/" + yearMonth + "/";
    }

    /**
     * 根据模块获取存储路径的相对路径（用于数据库存储）
     *
     * @param module 模块名称
     * @return 相对路径，如: workflow/2026-06/
     */
    public static String getRelativePath(String module) {
        // 安全加固（Semgrep PATH_TRAVERSAL_IN）：相对路径最终会被还原成绝对路径读取文件，
        // 入口处即校验 module，避免 ../../ 被写入数据库后再被拼接读取。
        SecurityPathUtils.validateSegment(module, "module");
        String monthPath = LocalDate.now().format(YEAR_MONTH_FORMATTER);
        return module + "/" + monthPath + "/";
    }

    /**
     * 确保目录存在，不存在则创建
     *
     * @param module 模块名称
     * @return 创建后的目录路径
     */
    public static String ensureDirectory(String module) {
        String path = getStoragePath(module);
        return ensureDirectoryPath(path);
    }

    /**
     * 确保目录存在，不存在则创建
     *
     * @param module 模块名称
     * @param yearMonth 年月，格式: yyyy-MM
     * @return 创建后的目录路径
     */
    public static String ensureDirectory(String module, String yearMonth) {
        String path = getStoragePath(module, yearMonth);
        return ensureDirectoryPath(path);
    }

    /**
     * 确保目录路径存在
     *
     * @param dirPath 目录路径
     * @return 目录路径
     */
    private static String ensureDirectoryPath(String dirPath) {
        try {
            Path path = Paths.get(dirPath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
            }
        } catch (Exception e) {
            throw new RuntimeException("创建存储目录失败: " + dirPath, e);
        }
        return dirPath;
    }

    /**
     * 拼接完整文件路径
     *
     * @param module 模块名称
     * @param fileName 文件名
     * @return 完整文件路径
     */
    public static String buildFilePath(String module, String fileName) {
        // 安全加固（Semgrep CUSTOM_INJECTION-2）：模块与文件名片段白名单校验，
        // 阻断外部输入携带 ../ 或路径分隔符逃逸存储根目录。
        SecurityPathUtils.validateSegment(module, "module");
        SecurityPathUtils.validateSegment(fileName, "fileName");
        return getStoragePath(module) + fileName;
    }

    /**
     * 拼接完整的相对路径（用于数据库存储）
     *
     * @param module 模块名称
     * @param fileName 文件名
     * @return 相对路径，如: workflow/2026-06/xxx.png
     */
    public static String buildRelativePath(String module, String fileName) {
        return getRelativePath(module) + fileName;
    }

    // ==================== 统一上传规则（ ====================

    /**
     * 判断模块标识是否在白名单内。
     *
     * <p>白名单而非黑名单：模块名会拼进磁盘路径，放行任意字符串等于把目录结构交给调用方
     * （{@code ../}、盘符、绝对路径都能落盘）。所有上传入口都必须走这里判定。</p>
     */
    public static boolean isAllowedModule(String module) {
        return normalizeModule(module) != null;
    }

    /**
     * 把模块标识归一成白名单内的目录名；未注册返回 {@code null}。
     *
     * <p>与 {@link #resolveModule(String, String)} 的区别：这里不兜底，
     * 调用方需要「非法即拒绝」时用它（例如 workflow 上传工具类要求显式报错）。</p>
     */
    public static String normalizeModule(String module) {
        if (module == null || module.isBlank()) {
            return null;
        }
        String normalized = module.trim().toLowerCase(Locale.ROOT);
        String alias = MODULE_ALIASES.get(normalized);
        if (alias != null) {
            return alias;
        }
        return ALLOWED_MODULES.contains(normalized) ? normalized : null;
    }

    /**
     * 把调用方传入的模块标识归一到白名单内的目录名。
     *
     * <p>非法、空、未注册一律回退 {@code defaultModule}（通常是 filemanager/common），
     * 既兼容历史调用方，又保证落盘目录永远在白名单内。</p>
     */
    public static String resolveModule(String module, String defaultModule) {
        String normalized = normalizeModule(module);
        return normalized != null ? normalized : defaultModule;
    }

    /**
     * 统一落盘：模块校验 + 目录创建 + 物理名生成 + 写盘，一次调用完成。
     *
     * <p>：抽这个方法的目的是收敛「各模块各写一遍」的落盘代码。
     * 此前轮播图、图标、合同、IM 语音/视频/文件六个入口各自 {@code UUID + transferTo}，
     * 命名规则、目录校验、异常类型全不一致，新增上传点时又要重抄一遍。
     * 统一规则见《docs/：</p>
     * <ul>
     *   <li>目录：{@code {basePath}/{module}/{yyyy-MM}/}，module 必须在白名单内；</li>
     *   <li>物理名：{@code UUID(去横杠)_纳秒时间戳.后缀}，与用户原始文件名解耦，
     *       阻断 {@code ../}、绝对路径、同名覆盖；</li>
     *   <li>返回：相对路径不带前导斜杠（入库存这个），访问 URL 带前导斜杠（前端展示用这个）。</li>
     * </ul>
     *
     * <p>本方法不做内容安全校验——各入口的可接受类型不同（图标只收图片、
     * 语音只收音频），调用方先用 {@code FileSecurityValidator} 做自己的白名单，
     * 再调这里落盘。</p>
     *
     * @param file   上传的文件
     * @param module 模块标识（不合法时回退 common）
     * @return 落盘结果
     */
    public static StoredFile save(MultipartFile file, String module) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("上传文件不能为空");
        }
        String resolvedModule = resolveModule(module, MODULE_COMMON);
        String originalName = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String suffix = FileSecurityValidator.extractSuffix(originalName);
        // extractSuffix 对含 / \ .. 等非法字符的后缀返回空串；但「原文有后缀、清洗后为空」
        // 说明调用方送来了畸形文件名（如 evil.sh/p），不能静默存成无后缀文件，直接拒。
        int lastDot = originalName.lastIndexOf('.');
        boolean rawSuffixPresent = lastDot >= 0 && lastDot < originalName.length() - 1;
        if (rawSuffixPresent && suffix.isEmpty()) {
            throw new ServiceException("文件扩展名不合法: " + originalName);
        }
        // 后缀参与物理文件名，必须挡住路径分隔符，否则 UUID 前缀也拦不住目录穿越
        if (suffix.indexOf('/') >= 0 || suffix.indexOf('\\') >= 0 || suffix.contains("..")) {
            throw new ServiceException("文件扩展名不合法: " + suffix);
        }

        String yearMonth = LocalDate.now().format(YEAR_MONTH_FORMATTER);
        String storedName = UUID.randomUUID().toString().replace("-", "")
                + "_" + System.nanoTime()
                + (suffix.isEmpty() ? "" : "." + suffix);
        String physicalPath = buildFilePath(resolvedModule, storedName);
        try {
            Path target = Paths.get(physicalPath);
            Path parent = target.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new ServiceException("文件上传失败: " + e.getMessage());
        }

        StoredFile stored = new StoredFile();
        stored.originalName = originalName;
        stored.storedName = storedName;
        stored.suffix = suffix;
        stored.module = resolvedModule;
        stored.yearMonth = yearMonth;
        stored.size = file.getSize();
        stored.contentType = file.getContentType();
        stored.physicalPath = physicalPath;
        stored.relativePath = buildRelativePath(resolvedModule, storedName);
        stored.url = "/" + stored.relativePath;
        return stored;
    }

    /**
     * 校验并归一业务登记接口收到的 {@code fileHref}。
     *
     * <p>：文件字节只从统一入口进之后，"附件登记"类接口改收 fileHref。
     * 这时 fileHref 变成外部入参，必须挡住两类越权：</p>
     * <ol>
     *   <li>路径穿越（{@code ../}、反斜杠、绝对路径）；</li>
     *   <li>引用不属于自己模块的文件（例如把别人上传的合同文件挂到流程附件上）。</li>
     * </ol>
     *
     * @param fileHref   统一入口返回的路径，可带前导斜杠
     * @param allowedModule 该登记接口允许的模块目录；null 表示只校验白名单，不限具体模块
     * @return 归一后的相对路径（不带前导斜杠，入库用这个）
     */
    public static String requireValidHref(String fileHref, String allowedModule) {
        if (fileHref == null || fileHref.isBlank()) {
            throw new ServiceException("fileHref 不能为空，请先用统一上传入口上传文件");
        }
        String normalized = fileHref.trim().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.contains("..") || normalized.contains("//") || normalized.isBlank()) {
            throw new ServiceException("fileHref 不合法: " + fileHref);
        }
        String[] segments = normalized.split("/");
        if (segments.length < 3) {
            throw new ServiceException("fileHref 格式应为 {模块}/{yyyy-MM}/{文件名}: " + fileHref);
        }
        String module = segments[0];
        String month = segments[1];
        // 模块必须在白名单内；指定了 allowedModule 时还要严格相等，挡住跨模块挂载
        if (!isAllowedModule(module) || (allowedModule != null && !normalizeModule(allowedModule).equals(module))) {
            throw new ServiceException("fileHref 不属于可引用的模块目录: " + fileHref);
        }
        if (!month.matches("\\d{4}-\\d{2}")) {
            throw new ServiceException("fileHref 的年月目录不合法: " + fileHref);
        }
        return normalized;
    }

    /**
     * 20261215-chenweihua：后缀 → 入库 file_type 分类。
     *
     * <p>原为 {@code AdminFileUploadController} 的私有方法，扫码上传需要同一套口径才能让两类入口落库的
     * file_type 完全一致（预览、封面生成按它分流），故收敛到这里供各上传入口共用。</p>
     */
    public static String guessFileType(String suffix) {
        return switch (suffix == null ? "" : suffix.toLowerCase(Locale.ROOT)) {
            case "folder" -> "folder";
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "image";
            case "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm" -> "video";
            case "mp3", "wav", "flac", "aac", "ogg", "wma" -> "audio";
            case "pdf" -> "pdf";
            case "doc", "docx" -> "word";
            case "xls", "xlsx" -> "excel";
            case "ppt", "pptx" -> "ppt";
            case "txt", "md", "json", "xml", "yaml", "yml" -> "text";
            case "zip", "rar", "7z", "tar", "gz" -> "zip";
            default -> "other";
        };
    }

    /** 统一落盘结果：字段名与各上传接口的既有返回保持一一对应，减少改造时的映射成本。 */
    @lombok.Getter
    public static class StoredFile {
        /** 用户原始文件名（展示用，可能与物理名完全不同） */
        private String originalName;
        /** 落盘物理文件名（UUID + 纳秒，唯一且不可猜测） */
        private String storedName;
        /** 小写后缀，不含点（如 png），无后缀为空串 */
        private String suffix;
        /** 实际生效的模块目录名（已经过白名单归一） */
        private String module;
        /** 年月目录，yyyy-MM */
        private String yearMonth;
        /** 文件大小（字节） */
        private long size;
        /** 上传时的 MIME 类型 */
        private String contentType;
        /** 绝对物理路径（入库 file_path 用这个） */
        private String physicalPath;
        /** 相对路径，不带前导斜杠（入库 file_href 用这个） */
        private String relativePath;
        /** 访问 URL，带前导斜杠（前端展示用这个） */
        private String url;
    }
}
