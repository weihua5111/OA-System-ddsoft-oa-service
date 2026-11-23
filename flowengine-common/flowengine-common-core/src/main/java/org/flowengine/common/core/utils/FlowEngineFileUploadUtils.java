package org.flowengine.common.core.utils;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * FlowEngine 统一文件上传工具类
 *
 * <p>参考 srjeeping 项目设计，实现本地磁盘存储的统一文件上传功能。
 *
 * <p>目录结构: {basePath}/{module}/{yyyy-MM}/
 * <p>示例: D:/uploads/workflow/2026-07/xxx.png
 *
 * <p>访问URL: /{module}/{yyyy-MM}/xxx.png
 * <p>WebMvcConfig 已配置 /{module}/** -> file:{basePath}
 *
 * @author 陈伟华
 */
@Slf4j
public class FlowEngineFileUploadUtils {

    // ==================== 业务模块常量 ====================
    /** 文件管理器 */
    public static final String MODULE_FILEMANAGER = "filemanager";
    /** 工作流 */
    public static final String MODULE_WORKFLOW = "workflow";
    /** 头像/图标 */
    public static final String MODULE_AVATAR = "avatar";
    /** PDF封面 */
    public static final String MODULE_PDF = "pdf";
    /** 轮播图 */
    public static final String MODULE_CAROUSEL = "carousel";
    /** 即时通讯 */
    public static final String MODULE_IM = "im";
    /** 表单 */
    public static final String MODULE_FORM = "form";
    /** 在线表单 */
    public static final String MODULE_ONLINEFORM = "onlineform";
    /** 社区 */
    public static final String MODULE_COMMUNITY = "community";
    /** 人员 */
    public static final String MODULE_PERSONNEL = "personnel";
    /** 应用 */
    public static final String MODULE_APP = "app";
    /** 知识库 */
    public static final String MODULE_WIKI = "wiki";
    /** 会议 */
    public static final String MODULE_MEETING = "meeting";
    /** OA项目 */
    public static final String MODULE_OAPROJECT = "oaproject";
    /** 电子书 */
    public static final String MODULE_EBOOK = "ebook";
    /** 新闻采集 */
    public static final String MODULE_NEWS = "news";
    /** 问卷 */
    public static final String MODULE_QUESTIONNAIRE = "questionnaire";
    /** 投票 */
    public static final String MODULE_VOTE = "vote";
    /** 首页 */
    public static final String MODULE_HOME = "home";
    /** 面板 */
    public static final String MODULE_PANEL = "panel";
    /** 报表 */
    public static final String MODULE_REPORT = "report";
    /** 知识库/文档库 */
    public static final String MODULE_LIBRARY = "library";
    /** 考勤 */
    public static final String MODULE_ATTENDANCE = "attendance";
    /** CMS内容管理 */
    public static final String MODULE_CMS = "cms";
    /** 笔记 */
    public static final String MODULE_NOTE = "note";
    /** 通用/其他 */
    public static final String MODULE_COMMON = "common";
    /** 合同附件（与 FileStorageUtils.MODULE_CONTRACT 同目录） */
    public static final String MODULE_CONTRACT = FileStorageUtils.MODULE_CONTRACT;
    /** CRM 附件（与 FileStorageUtils.MODULE_CRM 同目录） */
    public static final String MODULE_CRM = FileStorageUtils.MODULE_CRM;
    /** 新闻采集（与 FileStorageUtils.MODULE_NEWSCOLLECT 同目录，历史别名 news 自动映射过来） */
    public static final String MODULE_NEWSCOLLECT = FileStorageUtils.MODULE_NEWSCOLLECT;

    // ==================== 日期格式 ====================
    private static final DateTimeFormatter YEAR_MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM");

    // ==================== 安全配置 ====================
    /**
     * 禁止上传的文件类型（可执行文件、脚本、危险文件）
     * 覆盖所有平台：Windows、Linux、macOS、移动端、Web
     */
    private static final String FORBIDDEN_EXTENSIONS =
        // ==================== Windows 可执行文件和脚本 ====================
        ".exe,.msi,.msp,.msix,.appx,.cab,.msm,.scr,.pif,.gadget," +      // Windows 可执行
        ".bat,.cmd,.btm,.ws,.wsh,.wsf,.scf," +                           // Windows 批处理
        ".ps1,.psm1,.psd1,.ps1xml,.psc1,.pssc," +                        // PowerShell
        ".vbs,.vbe,.vbscript,.hta," +                                    // Windows 脚本
        ".lnk,.shortcut,.url," +                                          // 快捷方式
        ".reg,.rre," +                                                    // 注册表
        // ==================== Linux/Unix 可执行文件和脚本 ====================
        ".sh,.bash,.dash,.ash,.ksh,.csh,.tcsh,.zsh,.fish," +             // Shell 脚本
        ".profile,.bashrc,.bash_profile,.bash_history,.zshrc," +
        ".run,.bin,.out,.elf," +                                          // Linux 执行程序
        ".deb,.rpm,.snap,.flatpak,.appimage,.pkg," +                      // Linux 包
        // ==================== macOS 可执行文件 ====================
        ".dmg,.pkg,.prefPane,.qck,.sdk,.component,.kext,.appex,.app," +  // macOS
        ".command,.terminal," +                                            // macOS 脚本
        // ==================== 编程语言可执行文件 ====================
        ".jar,.war,.ear,.class,.jad," +                                   // Java
        ".py,.pyc,.pyo,.pyd,.pyw,.pyz,.pyp,.pypc,.pyi," +              // Python
        ".dll,.msil,.winmd,.tlb,.ocx,.netmodule," +                      // .NET
        ".so,.so.1,.so.2,.dylib,.a,.lib,.obj,.o,.bundle,.jnilib," +      // C/C++ 库
        ".js,.mjs,.cjs,.esm,.node,.njs,.jse," +                          // JavaScript
        ".rb,.rbw,.ruby,.rake,.gem," +                                    // Ruby
        ".pl,.pm,.pod,.t," +                                              // Perl
        ".php,.php3,.php4,.php5,.php7,.phtml,.phar," +                    // PHP
        ".go,.rs,.swift,.kt,.kts,.scala,.sc," +                          // 其他语言
        ".lua,.luac,.lub,.moon," +                                        // Lua
        // ==================== Web 脚本和可执行内容 ====================
        ".asp,.aspx,.jsp,.jspx,.jhtml,.jspf,.jsf,.stm,.shtm," +          // Web 脚本
        ".cgi,.fcgi,.plx,.axd,.soap,.rem,.htc," +                        // CGI 脚本
        ".svg,.xul,.mht,.mhtml,.part," +                                  // 可执行内容
        // ==================== 移动应用 ====================
        ".apk,.ipa,.app,.xap,.aab,.appbundle," +                          // 移动应用
        ".appco,.ipa,.tool," +                                            // iOS/macOS
        // ==================== 系统文件和驱动 ====================
        ".sys,.drv,.inf,.cat,.pnf,.fon,.com,.pif,.gpe,.gm6,.gm8,.gm16," + // 系统
        ".service,.timer,.socket,.mount,.target,.path,.slice," +           // Linux 服务
        ".desktop,.widget,.kdelnk,.favorite,.directory," +                  // 桌面配置
        // ==================== 其他危险格式 ====================
        ".printer,.theme,.cpl,.adml,.admx,.mof,.ins,.isp," +              // 系统配置
        ".job,.workflow,.download,.tmp,.temp," +                          // 临时/任务
        ".action,.workflow,.scpt,.applescript," +                          // 脚本自动化
        ".docm,.xlsm,.pptm,.dotm,.xlams,.otm," +                          // Office 宏
        ".mdb,.accdb,.adp,.mde,.ade,.accde,.accdr,";                      // 数据库

    // ==================== 默认配置 ====================
    /** 默认单文件最大大小: 100MB */
    private static long maxFileSize = 100 * 1024 * 1024;

    /** 默认请求最大大小: 200MB */
    private static long maxRequestSize = 200 * 1024 * 1024;

    // ==================== 初始化 ====================
    // 注意：basePath 通过 initBasePath() 方法从 FileStorageUtils 同步
    private static String basePath;

    /**
     * 同步 FileStorageUtils 的 basePath
     * 由 FlowEngineFileUploadAutoConfiguration 在启动时调用
     */
    public static void syncBasePath() {
        basePath = FileStorageUtils.getBasePath();
    }

    /**
     * 手动设置基础路径（如果需要覆盖 FileStorageUtils 的配置）
     * 建议使用 syncBasePath() 保持一致
     */
    public static void setBasePath(String path) {
        if (path != null && !path.isEmpty()) {
            // 确保路径以文件分隔符结尾
            basePath = path.endsWith("/") || path.endsWith("\\")
                ? path : path + "/";
        }
    }

    /**
     * 获取基础路径
     */
    public static String getBasePath() {
        return basePath;
    }

    /**
     * 设置最大文件大小
     */
    public static void setMaxFileSize(long maxFileSize) {
        FlowEngineFileUploadUtils.maxFileSize = maxFileSize;
    }

    /**
     * 获取最大文件大小
     */
    public static long getMaxFileSize() {
        return maxFileSize;
    }

    /**
     * 设置最大请求大小
     */
    public static void setMaxRequestSize(long maxRequestSize) {
        FlowEngineFileUploadUtils.maxRequestSize = maxRequestSize;
    }

    /**
     * 获取最大请求大小
     */
    public static long getMaxRequestSize() {
        return maxRequestSize;
    }

    // ==================== 核心上传方法 ====================

    /**
     * 上传单个文件到指定模块
     *
     * <p>存储结构: {basePath}/{module}/{yyyy-MM}/{filename}
     * <p>返回URL: /{module}/{yyyy-MM}/{filename}
     *
     * @param file   上传的文件
     * @param module 模块名称，使用 MODULE_* 常量
     * @return 上传结果，包含文件URL、文件名、文件大小等信息
     * @throws ServiceException 如果上传失败
     */
    public static FileUploadResult upload(MultipartFile file, String module) {
        return upload(file, module, null);
    }

    /**
     * 上传单个文件到指定模块，可指定年月
     *
     * @param file      上传的文件
     * @param module    模块名称
     * @param yearMonth 年月，格式 yyyy-MM，为空则使用当前年月
     * @return 上传结果
     */
    public static FileUploadResult upload(MultipartFile file, String module, String yearMonth) {
        validateFile(file);
        // 20260729-安全加固：防止 module 被传入用户控制的值，导致任意目录写。
        // 必须在工具类入口校验，前端任何传给 /flowengine/file/upload?module=xxx 的请求都会被拒绝。
        // 20261123-chenweihua：白名单收敛到 FileStorageUtils（全仓唯一一份），
        // 这里拿归一后的模块名落盘，历史别名（news）自动映射到现行目录。
        String resolvedModule = validateModule(module);
        validateYearMonth(yearMonth);
        return doUpload(file, resolvedModule, yearMonth);
    }

    /**
     * 上传 java.io.File 到指定模块
     *
     * <p>适用于后端代码需要上传已存在的文件
     *
     * @param file   要上传的文件
     * @param module 模块名称
     * @return 上传结果
     */
    public static FileUploadResult upload(File file, String module) {
        return upload(file, module, null);
    }

    /**
     * 上传 java.io.File 到指定模块，可指定年月
     *
     * @param file       要上传的文件
     * @param module    模块名称
     * @param yearMonth 年月，格式 yyyy-MM
     * @return 上传结果
     */
    public static FileUploadResult upload(File file, String module, String yearMonth) {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new ServiceException("文件不存在或不是有效文件");
        }
        // 20260729-安全加固：与 MultipartFile 版本一致校验 module
        String resolvedModule = validateModule(module);
        validateYearMonth(yearMonth);
        try {
            // 验证文件大小
            if (file.length() > maxFileSize) {
                throw new ServiceException("文件大小不能超过 " + formatFileSize(maxFileSize));
            }
            // 验证文件类型
            validateFileExtension(file.getName());
            // 执行上传
            return doUpload(file, resolvedModule, yearMonth);
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 批量上传文件到指定模块
     *
     * @param files  上传的文件列表
     * @param module 模块名称
     * @return 上传结果列表
     */
    public static List<FileUploadResult> uploadBatch(List<MultipartFile> files, String module) {
        return uploadBatch(files, module, null);
    }

    /**
     * 批量上传文件到指定模块，可指定年月
     *
     * @param files     上传的文件列表
     * @param module    模块名称
     * @param yearMonth 年月，格式 yyyy-MM，为空则使用当前年月
     * @return 上传结果列表
     */
    public static List<FileUploadResult> uploadBatch(List<MultipartFile> files, String module, String yearMonth) {
        List<FileUploadResult> results = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                results.add(upload(file, module, yearMonth));
            } catch (ServiceException e) {
                log.error("批量上传失败: {}", file.getOriginalFilename(), e);
                throw e;
            }
        }
        return results;
    }

    /**
     * 上传文件到指定模块，并返回数据库存储用的相对路径
     *
     * <p>适用于需要将路径存入数据库的场景
     *
     * @param file   上传的文件
     * @param module 模块名称
     * @return 数据库存储用的相对路径，格式: {module}/{yyyy-MM}/{filename}
     */
    public static String uploadAndGetPath(MultipartFile file, String module) {
        FileUploadResult result = upload(file, module);
        return result.getRelativePath();
    }

    // ==================== 核心逻辑 ====================

    /**
     * 执行文件上传（MultipartFile）
     */
    private static FileUploadResult doUpload(MultipartFile file, String module, String yearMonth) {
        try {
            // 1. 获取原始文件名
            String originalFilename = file.getOriginalFilename();
            if (originalFilename == null || originalFilename.isEmpty()) {
                throw new ServiceException("文件名为空");
            }

            // 2. 处理文件名：去除空格
            originalFilename = originalFilename.replaceAll("\\s+", "");

            // 3. 提取后缀
            String suffix = "";
            int lastDot = originalFilename.lastIndexOf(".");
            if (lastDot > 0) {
                suffix = originalFilename.substring(lastDot);
            }

            // 4. 生成新文件名: UUID_nanoTime后缀
            String newFilename = generateFileName(suffix);
            // 【2026-09-30 修复（chenweihua）】suffix 取自原始文件名，阻断路径分隔符注入逃逸存储根目录（Semgrep PATH_TRAVERSAL-IN）
            if (newFilename.contains("/") || newFilename.contains("\\")) {
                throw new ServiceException("文件扩展名不合法");
            }

            // 5. 获取年月路径
            if (yearMonth == null || yearMonth.isEmpty()) {
                yearMonth = LocalDate.now().format(YEAR_MONTH_FORMATTER);
            }

            // 6. 确保目录存在
            String storagePath = ensureDirectory(module, yearMonth);

            // 7. 保存文件
            Path targetPath = Paths.get(storagePath, newFilename);
            file.transferTo(targetPath.toFile());

            // 8. 构建返回结果
            return buildResult(originalFilename, newFilename, suffix, file.getSize(),
                    file.getContentType(), module, yearMonth, targetPath.toString());
        } catch (IOException e) {
            log.error("[FlowEngineFileUpload] 上传失败: {}", e.getMessage(), e);
            throw new ServiceException("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 执行文件上传（File）
     */
    private static FileUploadResult doUpload(File file, String module, String yearMonth) {
        try {
            // 1. 获取原始文件名
            String originalFilename = file.getName();
            if (originalFilename == null || originalFilename.isEmpty()) {
                throw new ServiceException("文件名为空");
            }

            // 2. 处理文件名：去除空格
            originalFilename = originalFilename.replaceAll("\\s+", "");

            // 3. 提取后缀
            String suffix = "";
            int lastDot = originalFilename.lastIndexOf(".");
            if (lastDot > 0) {
                suffix = originalFilename.substring(lastDot);
            }

            // 4. 生成新文件名: UUID_nanoTime后缀
            String newFilename = generateFileName(suffix);
            // 【2026-09-30 修复（chenweihua）】suffix 取自原始文件名，阻断路径分隔符注入逃逸存储根目录（Semgrep PATH_TRAVERSAL-IN）
            if (newFilename.contains("/") || newFilename.contains("\\")) {
                throw new ServiceException("文件扩展名不合法");
            }

            // 5. 获取年月路径
            if (yearMonth == null || yearMonth.isEmpty()) {
                yearMonth = LocalDate.now().format(YEAR_MONTH_FORMATTER);
            }

            // 6. 确保目录存在
            String storagePath = ensureDirectory(module, yearMonth);

            // 7. 保存文件
            Path targetPath = Paths.get(storagePath, newFilename);
            Files.copy(file.toPath(), targetPath);

            // 8. 获取文件类型
            String contentType = Files.probeContentType(targetPath);
            if (contentType == null) {
                contentType = "application/octet-stream";
            }

            // 9. 构建返回结果
            return buildResult(originalFilename, newFilename, suffix, file.length(),
                    contentType, module, yearMonth, targetPath.toString());
        } catch (IOException e) {
            log.error("[FlowEngineFileUpload] 上传失败: {}", e.getMessage(), e);
            throw new ServiceException("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 构建上传结果
     */
    private static FileUploadResult buildResult(String originalFilename, String newFilename,
            String suffix, long fileSize, String contentType, String module,
            String yearMonth, String physicalPath) {
        FileUploadResult result = new FileUploadResult();
        result.setOriginalFilename(originalFilename);
        result.setFilename(newFilename);
        result.setSuffix(suffix);
        result.setFileSize(fileSize);
        result.setContentType(contentType);
        result.setModule(module);
        result.setYearMonth(yearMonth);

        // URL: /{module}/{yyyy-MM}/{filename}
        String url = "/" + module + "/" + yearMonth + "/" + newFilename;
        result.setUrl(url);

        // 相对路径: {module}/{yyyy-MM}/{filename}
        String relativePath = module + "/" + yearMonth + "/" + newFilename;
        result.setRelativePath(relativePath);

        // 完整物理路径
        result.setPhysicalPath(physicalPath);

        log.info("[FlowEngineFileUpload] 上传成功: original={}, new={}, url={}, size={}",
            originalFilename, newFilename, url, fileSize);

        return result;
    }

    /**
     * 生成唯一文件名
     * <p>格式: {UUID去掉横杠}{纳秒时间戳}{后缀}
     * <p>示例: abc123def456_1234567890123456.png
     */
    private static String generateFileName(String suffix) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String nanoTime = String.valueOf(System.nanoTime());
        return uuid + "_" + nanoTime + suffix;
    }

    /**
     * 验证文件
     */
    private static void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("上传文件不能为空");
        }

        // 检查文件大小
        if (file.getSize() > maxFileSize) {
            throw new ServiceException("文件大小不能超过 " + formatFileSize(maxFileSize));
        }

        // 检查文件名
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isEmpty()) {
            throw new ServiceException("文件名为空");
        }

        // 检查禁止上传的类型
        validateFileExtension(originalFilename);
    }

    /**
     * 20260729-新增：校验 module 参数。
     * 要求：
     *   1. 非空。
     *   2. 必须在模块白名单内（白名单唯一来源是 {@link FileStorageUtils}，本类不再自己维护一份）。
     *   3. 仅允许 [a-z0-9_-]，禁止 .. 、/ 、\ 等路径分隔符和特殊字符，防止任意目录写。
     *
     * @return 归一后的模块目录名（历史别名会被映射到现行目录）
     */
    private static String validateModule(String module) {
        if (module == null || module.isEmpty()) {
            throw new ServiceException("module 参数不能为空");
        }
        // 长度上限
        if (module.length() > 32) {
            throw new ServiceException("module 参数长度超限: " + module);
        }
        // 字符白名单
        if (!module.matches("[a-zA-Z0-9_-]+")) {
            throw new ServiceException("module 参数含非法字符（只允许字母/数字/下划线/中划线）: " + module);
        }
        // 业务白名单：统一由 FileStorageUtils 判定，别名（如 news）在此归一
        String resolved = FileStorageUtils.normalizeModule(module);
        if (resolved == null) {
            throw new ServiceException("module 参数未注册: " + module);
        }
        return resolved;
    }

    /**
     * 20260729-新增：校验 yearMonth 形如 yyyy-MM，允许 null（走默认当前年月）。
     */
    private static void validateYearMonth(String yearMonth) {
        if (yearMonth == null || yearMonth.isEmpty()) {
            return;
        }
        if (!yearMonth.matches("^\\d{4}-(0[1-9]|1[0-2])$")) {
            throw new ServiceException("yearMonth 参数格式错误（应为 yyyy-MM）: " + yearMonth);
        }
    }

    /**
     * 验证文件扩展名
     *
     * @param filename 文件名
     */
    private static void validateFileExtension(String filename) {
        String suffix = "";
        int lastDot = filename.lastIndexOf(".");
        if (lastDot > 0) {
            suffix = filename.substring(lastDot).toLowerCase();
        }

        if (FORBIDDEN_EXTENSIONS.contains(suffix)) {
            throw new ServiceException("禁止上传此类文件: " + suffix);
        }

        // 安全加固：本工具类的落盘产物会被 WebMvcConfig 映射成匿名可读的静态资源，
        // 而上面的黑名单只覆盖可执行/脚本类，不含 html/xml/svg 这类「能跑脚本」的后缀。
        // 不叠加判定时，登录用户上传 x.html 到 /im 等目录后，匿名访问即可同源执行脚本（存储型 XSS）。
        // 与 AdminFileUploadController 等 5 个已加固入口对齐，复用统一名单与统一后缀提取口径。
        String normalizedSuffix = org.flowengine.common.core.security.FileSecurityValidator.extractSuffix(filename);
        if (org.flowengine.common.core.security.FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(normalizedSuffix)) {
            throw new ServiceException("禁止上传可执行脚本的网页类文件: ." + normalizedSuffix);
        }
    }

    /**
     * 确保目录存在，不存在则创建
     *
     * @param module    模块名称
     * @param yearMonth 年月，格式 yyyy-MM
     * @return 目录路径
     */
    public static String ensureDirectory(String module, String yearMonth) {
        // 防御路径遍历：module / yearMonth 同为拼入存储路径的外部片段，先校验合法性再收口到根目录内
        SecurityPathUtils.validateSegment(module, "module");
        SecurityPathUtils.validateSegment(yearMonth, "yearMonth");
        String dirPath = SecurityPathUtils.resolveWithinRoot(basePath, module + "/" + yearMonth + "/");
        try {
            Path path = Paths.get(dirPath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
                log.info("[FlowEngineFileUpload] 创建目录: {}", dirPath);
            }
        } catch (IOException e) {
            log.error("[FlowEngineFileUpload] 创建目录失败: {}", dirPath, e);
            throw new ServiceException("创建存储目录失败: " + dirPath);
        }
        return dirPath;
    }

    /**
     * 删除文件
     *
     * @param relativePath 数据库中存储的相对路径，如: workflow/2026-07/xxx.png
     */
    public static boolean deleteFile(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return false;
        }
        // 防御路径遍历：相对路径拼入基目录前先校验不越出根目录
        String fullPath = SecurityPathUtils.resolveWithinRoot(basePath, relativePath);
        try {
            Path path = Paths.get(fullPath);
            return Files.deleteIfExists(path);
        } catch (IOException e) {
            log.error("[FlowEngineFileUpload] 删除文件失败: {}", fullPath, e);
            return false;
        }
    }

    /**
     * 检查文件是否存在
     *
     * @param relativePath 数据库中存储的相对路径
     */
    public static boolean exists(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return false;
        }
        // 防御路径遍历：相对路径拼入基目录前先校验不越出根目录
        String fullPath = SecurityPathUtils.resolveWithinRoot(basePath, relativePath);
        return Files.exists(Paths.get(fullPath));
    }

    /**
     * 获取文件的物理路径
     *
     * @param relativePath 数据库中存储的相对路径
     */
    public static String getPhysicalPath(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return null;
        }
        // 防御路径遍历：相对路径拼入基目录前先校验不越出根目录
        return SecurityPathUtils.resolveWithinRoot(basePath, relativePath);
    }

    /**
     * 获取文件的访问URL
     *
     * @param relativePath 数据库中存储的相对路径
     */
    public static String getAccessUrl(String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return null;
        }
        // relativePath 格式: {module}/{yyyy-MM}/{filename}
        // URL 格式: /{module}/{yyyy-MM}/{filename}
        return "/" + relativePath;
    }

    // ==================== 工具方法 ====================

    /**
     * 格式化文件大小
     */
    public static String formatFileSize(long size) {
        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.2f KB", size / 1024.0);
        } else if (size < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", size / 1024.0 / 1024.0);
        } else {
            return String.format("%.2f GB", size / 1024.0 / 1024.0 / 1024.0);
        }
    }

    /**
     * 获取文件后缀名
     */
    public static String getSuffix(String filename) {
        if (filename == null || filename.isEmpty()) {
            return "";
        }
        int lastDot = filename.lastIndexOf(".");
        if (lastDot > 0) {
            return filename.substring(lastDot);
        }
        return "";
    }

    /**
     * 获取不带后缀的文件名
     */
    public static String getNameWithoutSuffix(String filename) {
        if (filename == null || filename.isEmpty()) {
            return "";
        }
        int lastDot = filename.lastIndexOf(".");
        if (lastDot > 0) {
            return filename.substring(0, lastDot);
        }
        return filename;
    }

    // ==================== 结果类 ====================

    /**
     * 文件上传结果
     */
    @lombok.Data
    public static class FileUploadResult {
        /** 原始文件名 */
        private String originalFilename;
        /** 新文件名（系统生成） */
        private String filename;
        /** 文件后缀 */
        private String suffix;
        /** 文件大小 */
        private long fileSize;
        /** 文件MIME类型 */
        private String contentType;
        /** 模块名称 */
        private String module;
        /** 年月 */
        private String yearMonth;
        /** 访问URL: /{module}/{yyyy-MM}/{filename} */
        private String url;
        /** 相对路径: {module}/{yyyy-MM}/{filename} */
        private String relativePath;
        /** 物理路径 */
        private String physicalPath;

        @Override
        public String toString() {
            return "FileUploadResult{" +
                "originalFilename='" + originalFilename + '\'' +
                ", filename='" + filename + '\'' +
                ", suffix='" + suffix + '\'' +
                ", fileSize=" + fileSize +
                ", url='" + url + '\'' +
                ", relativePath='" + relativePath + '\'' +
                '}';
        }
    }
}
