package org.flowengine.appfa.compat.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.core.util.IdUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 20261027-chenweihua-appfa文件上传（自 srjeeping CommonFileUploadServlet / FileUploadServer 1:1 迁移）。
 * 存储目录复刻旧 userfiles 语义：{flowengine.file-root}/userfiles/{direName}/{yyyy-MM}/{uuid}.{ext}，
 * 相对URL /userfiles/... 由 FaWebMvcConfig 映射成静态资源直接可访（appfa vite 的 /userfiles 代理已存在）。
 * 与旧一致不写库——头像/附件路径由业务表列（fa_user_profile.photo / learning_record.*_urls）引用。
 * <p>
 * 20261028-安全整改（BUG-005，审计 P0）：扩展名由黑名单改为白名单。
 * 原黑名单不含 html/htm/svg，匿名即可上传此类文件并被同源静态伺服（Content-Type: text/html）
 * 原样渲染，形成存储型 XSS 通道（已实测复现）。白名单只允许确定安全的媒体/文档/压缩类型，
 * 所有可能被浏览器直接执行的类型（html/svg/xhtml/js/css/xml/ttf 外的一切脚本载体）一律拒绝。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa")
public class FaUploadController {

    /** 旧 Servlet 校验的最大目录层：direName 白名单化防目录穿越（旧实现未防，属修复而非偏离） */
    private static final Set<String> ALLOWED_DIRS = Set.of("task", "learning", "im", "avatar", "common", "filemanager", "tabbar");

    /** 旧 CommonFileUploadServlet 的拒绝扩展名清单，原样保留 */
    private static final Set<String> FORBIDDEN_EXT = Set.of("exe", "js", "bat", "cmd", "sh", "jsp", "jspx", "jar", "war", "dll", "so");

    /**
     * 20261028-安全整改（BUG-005）：允许上传的扩展名白名单。
     * 覆盖图片/常见文档/音视频/压缩/安装包/字体，供业务各场景合法使用；
     * 凡不在白名单（尤其 html/htm/xhtml/svg/svgz/xml/js/css 等可执行或可携带脚本的类型）一律拒绝。
     */
    private static final Set<String> ALLOWED_EXT = Set.of(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "ico",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md",
        "mp3", "wav", "ogg", "m4a", "aac", "flac",
        "mp4", "mov", "avi", "mkv", "webm", "flv",
        "zip", "rar", "7z", "gz", "tar",
        "apk", "ipa",
        "ttf", "otf", "woff", "woff2");

    // 复用 oa-service 全局文件根：flowengine-appfa-compat 与主程序同进程，直接读配置
    @Value("${file.upload.path:${FLOWENGINE_FILE_ROOT:}}")
    private String fileRoot;

    /**
     * 通用上传：POST /fa/admin/common/upload（multipart，字段 file，参数 direName）
     * appfa 头像上传消费 data.relativeUrl；学习附件消费 data.url||data.relativeUrl。
     */
    @PostMapping("/admin/common/upload")
    public FaResult commonUpload(@RequestParam(value = "file", required = false) MultipartFile file,
                                 @RequestParam(value = "upfile", required = false) MultipartFile upfile,
                                 @RequestParam(value = "avatar", required = false) MultipartFile avatar,
                                 @RequestParam(value = "direName", required = false) String direName,
                                 HttpServletRequest request) {
        // 旧 servlet 的登录校验依赖 Shiro session；appfa learning 页 XHR 上传实际不带认证头也能用
        // （旧环境同路径实测可传），1:1 迁移不收紧：登录态有则记，无则匿名放行，
        // 目录白名单/扩展名黑名单/大小限制保持不变
        MultipartFile f = firstNonNull(file, upfile, avatar);
        if (f == null || f.isEmpty()) {
            return FaResult.fail("110901", "文件不能为空");
        }
        if (direName == null || direName.isBlank()) {
            return FaResult.fail("110902", "缺少上传目录参数 direName");
        }
        String dir = ALLOWED_DIRS.contains(direName) ? direName : "common";
        String original = f.getOriginalFilename() == null ? "file" : f.getOriginalFilename();
        String ext = original.contains(".")
            ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "bin";
        if (FORBIDDEN_EXT.contains(ext) || !ALLOWED_EXT.contains(ext)) {
            return FaResult.fail("40040", "不允许的文件类型: " + ext);
        }

        String yearMonth = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String fileName = IdUtil.fastSimpleUUID() + "." + ext;
        Path targetDir = userfilesRoot().resolve(dir).resolve(yearMonth);
        try {
            Files.createDirectories(targetDir);
            Path target = targetDir.resolve(fileName);
            f.transferTo(target.toFile());
        } catch (IOException e) {
            log.error("[FaUpload] 落盘失败", e);
            return FaResult.fail("110903", "文件保存失败");
        }
        String relativeUrl = "/userfiles/" + dir + "/" + yearMonth + "/" + fileName;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", relativeUrl);
        data.put("relativeUrl", relativeUrl);
        data.put("fileName", original);
        data.put("fileSize", f.getSize());
        return FaResult.ok(data).message("上传成功");
    }

    /**
     * IM/通用上传：POST /fa/admin/FileUploadServer/uploadFile（multipart，字段 file，参数 type/direName）
     * 旧实现返回 data:[列表]；appfa 聊天实际消费 data.data.url/path/fileName/fileSize（对象形态取用），
     * 这里直接返回对象形态（Map），appfa 端 `data.data.url` 成立；旧版列表兼容交给前端兜底链。
     */
    @PostMapping("/admin/FileUploadServer/uploadFile")
    public FaResult uploadFile(@RequestParam(value = "file", required = false) MultipartFile file,
                               @RequestParam(value = "type", required = false) String type,
                               @RequestParam(value = "direName", required = false) String direName) {
        // 旧 FileUploadServer 不校验登录（聊天页上传的 header 口径也不可靠），1:1 保持匿名落盘；
        // 扩展名黑名单与目录白名单校验不变
        if (file == null || file.isEmpty()) {
            return FaResult.fail("110901", "文件不能为空");
        }
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = original.contains(".")
            ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "bin";
        if (FORBIDDEN_EXT.contains(ext) || !ALLOWED_EXT.contains(ext)) {
            return FaResult.fail("40040", "不允许的文件类型: " + ext);
        }
        String dir = (type != null && ALLOWED_DIRS.contains(type)) ? type
            : (direName != null && ALLOWED_DIRS.contains(direName)) ? direName : "im";
        String yearMonth = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String fileName = IdUtil.fastSimpleUUID() + "." + ext;
        Path targetDir = userfilesRoot().resolve(dir).resolve(yearMonth);
        try {
            Files.createDirectories(targetDir);
            file.transferTo(targetDir.resolve(fileName).toFile());
        } catch (IOException e) {
            log.error("[FaUpload] IM文件落盘失败", e);
            return FaResult.fail("110903", "文件保存失败");
        }
        String relativeUrl = "/userfiles/" + dir + "/" + yearMonth + "/" + fileName;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", relativeUrl);
        data.put("path", relativeUrl);
        data.put("relativeUrl", relativeUrl);
        data.put("fileName", original);
        data.put("fileSize", file.getSize());
        return FaResult.ok(data).message("上传成功");
    }

    /** 学习附件上传：POST /fa/api/learning/file/upload（multipart file，数字 code 口径） */
    @PostMapping("/api/learning/file/upload")
    public Map<String, Object> learningUpload(@RequestParam(value = "file", required = false) MultipartFile file,
                                              HttpServletRequest request) {
        Map<String, Object> out = new LinkedHashMap<>();
        // learning 通道旧版 anon，无登录也可传（学生端家庭设备无账号体系）
        if (file == null || file.isEmpty()) {
            out.put("code", 5002);
            out.put("message", "文件参数不能为空");
            out.put("data", null);
            return out;
        }
        String original = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = original.contains(".")
            ? original.substring(original.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "bin";
        if (FORBIDDEN_EXT.contains(ext) || !ALLOWED_EXT.contains(ext)) {
            out.put("code", 5002);
            out.put("message", "不允许的文件类型: " + ext);
            out.put("data", null);
            return out;
        }
        String yearMonth = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String fileName = IdUtil.fastSimpleUUID() + "." + ext;
        Path targetDir = userfilesRoot().resolve("learning").resolve(yearMonth);
        try {
            Files.createDirectories(targetDir);
            file.transferTo(targetDir.resolve(fileName).toFile());
        } catch (IOException e) {
            out.put("code", 5002);
            out.put("message", "文件保存失败");
            out.put("data", null);
            return out;
        }
        // appfa edit-form 消费 data.relativeUrl || data.url；旧版只有 data.url
        String relativeUrl = "/userfiles/learning/" + yearMonth + "/" + fileName;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", relativeUrl);
        data.put("relativeUrl", relativeUrl);
        data.put("fileName", original);
        data.put("fileSize", file.getSize());
        out.put("code", 0);
        out.put("message", "上传成功");
        out.put("data", data);
        return out;
    }

    private Path userfilesRoot() {
        String root = fileRoot == null || fileRoot.isBlank()
            // 与 FileStorageUtils 同默认值（保持单进程内路径口径一致）
            ? (System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH).contains("win")
                ? "D:/flowengine/uploads/" : "/opt/flowengine/uploads/")
            : fileRoot;
        root = root.replace('\\', '/');
        if (!root.endsWith("/")) {
            root = root + "/";
        }
        return Paths.get(root + "userfiles");
    }

    private static MultipartFile firstNonNull(MultipartFile... arr) {
        for (MultipartFile m : arr) {
            if (m != null && !m.isEmpty()) {
                return m;
            }
        }
        return null;
    }
}
