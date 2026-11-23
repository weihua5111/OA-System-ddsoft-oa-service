package org.flowengine.common.core.utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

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
    // 20261104-chenweihua 合同附件目录，前端上传时固定传 direName=contract
    public static final String MODULE_CONTRACT = "contract";         // 合同附件
    // 20261123-chenweihua CRM 附件目录（任务详情相关附件等），前端上传时固定传 direName=crm
    public static final String MODULE_CRM = "crm";                   // CRM附件

    // ==================== 通用模块 ====================
    public static final String MODULE_COMMON = "common";            // 通用/其他（未匹配到模块时使用）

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
}
