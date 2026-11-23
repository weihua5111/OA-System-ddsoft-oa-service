package org.flowengine.filemanager.web.admin;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileTempStateService;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * 文件上传兼容 Controller —— 全系统统一附件上传入口。
 *
 * <p><b>统一约定（必须遵守，见《docs/20260812-统一附件上传使用指南.md》）</b>：</p>
 * <ul>
 *   <li>所有业务模块的文件上传都走 {@code POST /admin/file_upload/direct}，不要再各自新写上传接口。</li>
 *   <li>通过请求参数 {@code type} 指定模块标识（如 im、workflow、avatar），存储路径为
 *       {@code {basePath}/{type}/{yyyy-MM}/{fileName}}，静态映射 {@code /{type}/**} 由 WebMvcConfig 统一注册。</li>
 *   <li>返回结构固定为 {@code data: [{id, fileName, fileSize, fileType, fileHref}]}，
 *       {@code fileHref} 是相对访问路径（如 {@code /im/2026-09/xxx.png}），数据库只存相对路径。</li>
 *   <li>前端统一复用 {@code uploadFile(file, module)}（见 src/service/api/system/personal-setting.ts），
 *       不要手工拼 FormData 或重复造上传函数。</li>
 * </ul>
 *
 * <p>2026-09-01 改造：原先这里把 {@code MODULE_NAME} 写死为 {@code filemanager}，导致所有模块
 * 上传都落盘到 filemanager 目录，{@code type} 参数形同虚设。现改为按 {@code type} 路由，
 * 未传或未知模块时回退到 {@code filemanager}（兼容旧调用方）。</p>
 */
@Slf4j
@RestController
@RequestMapping("/admin/file_upload")
public class AdminFileUploadController {

    /**
     * 默认模块标识：未传 {@code type} 或 {@code type} 非法时使用（兼容历史 filemanager 调用方）。
     * 对应存储路径: {basePath}/filemanager/yyyy-MM/
     */
    private static final String DEFAULT_MODULE = FileStorageUtils.MODULE_FILEMANAGER;

    private final FeFileOperationService operationService;
    private final FeFileManagerMapper fileManagerMapper;
    private final FeFileAuthShareService authShareService;
    // 20261005-chenweihua：文件存储端口，上传落盘/预览/下载读取统一走存储抽象
    private final FileStorage fileStorage;
    // 20261123-chenweihua：临时态维护（上传成功但业务未登记的文件 72h 后回收）
    private final FeFileTempStateService tempStateService;

    public AdminFileUploadController(FeFileOperationService operationService,
                                     FeFileManagerMapper fileManagerMapper,
                                     FeFileAuthShareService authShareService,
                                     FileStorage fileStorage,
                                     FeFileTempStateService tempStateService) {
        this.operationService = operationService;
        this.fileManagerMapper = fileManagerMapper;
        this.authShareService = authShareService;
        this.fileStorage = fileStorage;
        this.tempStateService = tempStateService;
    }

    /**
     * 文件上传（直接上传）
     * POST /admin/file_upload/direct
     *
     * <p>全系统统一上传入口：{@code type} 决定存储模块目录。前端用 {@code uploadFile(file, module)}
     * 上传，把模块标识传进来。返回的 {@code fileHref} 即前端展示用的相对访问路径。</p>
     */
    @PostMapping("/direct")
    public R<List<Map<String, Object>>> uploadDirect(
            @RequestParam(value = "upfile", required = false) MultipartFile upfile,
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "path", required = false) String path,
            @RequestParam(value = "parentId", required = false) String parentId,
            @RequestParam(value = "type", required = false, defaultValue = "normal") String type) {
        try {
            // 兼容不同前端版本：有的字段名叫 upfile，有的叫 file。
            // 这里统一兜底，避免前端升级或组件切换时因为字段名不一致而直接拒绝上传。
            MultipartFile uploadFile = resolveUploadFile(upfile, file);
            if (uploadFile == null || uploadFile.isEmpty()) {
                return R.fail("请选择要上传的文件");
            }

            // 安全验证：限制可上传内容，避免仅靠后缀名判断。
            FileSecurityValidator.ValidationResult validation = FileSecurityValidator.validate(uploadFile);
            if (!validation.isValid()) {
                log.warn("[Admin文件上传] 安全验证失败: {}, filename={}",
                    validation.getMessage(), validation.getOriginalName());
                return R.fail(validation.getMessage());
            }

            // 20261018-chenweihua-安全整改（H-8）：与 FeFileManagerController 同因同解，
            // validate() 不拦 html/svg/xml，而落盘目录静态映射 + security.excludes 的
            // /**/*.html 会让上传的脚本文件匿名可访问，构成同源存储型 XSS。
            String originalFilename = uploadFile.getOriginalFilename();
            String suffix = extractSuffix(originalFilename);
            if (FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(suffix)) {
                log.warn("[Security] 管理端上传命中可执行脚本后缀: filename={}, suffix={}",
                    originalFilename, suffix);
                return R.fail("不支持的文件类型: ." + suffix);
            }

            // 按 type 路由模块目录。type 必须是 FileStorageUtils 中预定义的合法模块，
            // 防止恶意传参（如 ../../、绝对路径）造成目录穿越。
            String module = resolveModule(type);

            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();

            // 按模块自动生成目录，保存路径与前端返回的 fileHref 保持一致。
            // 安全加固（Semgrep CUSTOM_INJECTION-2）：落盘文件名与展示名解耦，物理文件名使用 UUID，
            // 阻止用户可控文件名携带 ../、绝对路径或特殊字符造成路径穿越/文件覆盖，前端展示仍用原名。
            String saveDir = fileStorage.ensureDirectory(module);
            String savedName = UUID.randomUUID() + (suffix.isEmpty() ? "" : "." + suffix);
            String savePath = Paths.get(saveDir, savedName).toString();
            try (InputStream uploadIn = uploadFile.getInputStream()) {
                fileStorage.write(uploadIn, savePath);
            }

            String fileHref = "/" + FileStorageUtils.buildRelativePath(module, savedName).replace(" ", "%20");
            String fileType = guessFileType(suffix);

            // 持久化文件记录，后续页面回显、下载、权限控制都依赖这里。
            Long parentIdLong = parentId != null && !parentId.isEmpty() ? Long.parseLong(parentId) : null;
            Long fileId = operationService.saveUploadedFile(
                originalFilename, uploadFile.getSize(), fileType, suffix,
                fileHref, savePath, parentIdLong, userId, userName
            );

            // 20261123-chenweihua：没有 parentId 的属于"业务先传文件、随后再登记"的用法，
            // 打临时态；72h 内没被业务登记就由定时任务回收，避免登记失败留下孤儿文件。
            // 带 parentId 的是文件管理器里的正式落盘，直接视为已确认。
            if (parentIdLong == null) {
                tempStateService.markTemp(fileId);
            }

            // 保持返回结构稳定，便于前端用最小改动对接。
            List<Map<String, Object>> result = new ArrayList<>();
            Map<String, Object> fileInfo = new HashMap<>();
            fileInfo.put("id", fileId);
            fileInfo.put("fileName", originalFilename);
            fileInfo.put("fileSize", uploadFile.getSize());
            fileInfo.put("fileType", fileType);
            fileInfo.put("fileHref", fileHref);
            // 20261123-chenweihua：老页面/老组件按 url、relativePath 取值，统一入口是唯一落盘方，
            // 这里直接给出同一路径的三个别名，避免为了拿"url"再保留第二套上传端点。
            fileInfo.put("url", fileHref);
            fileInfo.put("relativePath", fileHref.startsWith("/") ? fileHref.substring(1) : fileHref);
            fileInfo.put("name", originalFilename);
            fileInfo.put("size", uploadFile.getSize());
            result.add(fileInfo);

            log.info("[Admin文件上传] 成功: filename={}, size={}, type={}, userId={}, savePath={}",
                originalFilename, uploadFile.getSize(), suffix, userId, savePath);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Admin文件上传] 失败: {}", e.getMessage(), e);
            return R.fail("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 兼容前端不同字段名的上传文件参数。
     * <p>优先使用 upfile，后兼容 file，避免老页面、新页面同时存在时互相影响。</p>
     */
    private MultipartFile resolveUploadFile(MultipartFile upfile, MultipartFile file) {
        if (upfile != null && !upfile.isEmpty()) {
            return upfile;
        }
        return file;
    }

    /**
     * 将请求的 {@code type} 校验并归一到合法模块标识。
     *
     * <p>模块标识必须来自 {@link FileStorageUtils} 的模块白名单，避免前端传任意字符串
     * （如 {@code ../../}、盘符）造成目录穿越或污染目录结构。未匹配时回退默认模块。</p>
     *
     * <p>20261123-chenweihua：判定逻辑收敛到 {@code FileStorageUtils.resolveModule}。
     * 此前本方法手抄了一份白名单，和 {@code FlowEngineFileUploadUtils} 那份对不上
     * （缺 contract/crm、新闻目录写成 news），同一个 type 在不同上传入口落盘目录不同。</p>
     *
     * @param type 前端传入的模块标识（可能为 normal 或空）
     * @return 合法模块标识
     */
    private String resolveModule(String type) {
        return FileStorageUtils.resolveModule(type, DEFAULT_MODULE);
    }

    /**
     * 文件在线预览。
     *
     * <p>与下载接口分离，避免图片使用 application/octet-stream + attachment 响应后
     * 被浏览器当作附件下载而不能在 img 标签中显示。</p>
     */
    @GetMapping("/preview")
    public void preview(@RequestParam String path, jakarta.servlet.http.HttpServletResponse response) {
        try {
            String decodedPath = java.net.URLDecoder.decode(path, java.nio.charset.StandardCharsets.UTF_8);
            FeFileManagerPO fileRecord = fileManagerMapper.selectLatestByFileHref(decodedPath);
            if (fileRecord == null || fileRecord.getFilePath() == null) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            // ✅ R2-C 审计 C-03：按 fileHref 预览前校验归属/授权（所有者 / 显式授权 / 有效分享），
            // 杜绝拿到他人 fileHref 即可在线预览原文
            String userId = LoginHelper.getUserIdStr();
            if (!authShareService.canDownload(fileRecord.getId(), userId)) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            // 统一文件管理会记录上传时的真实物理路径。运行目录可能随 IDE/部署方式变化，
            // 因此预览必须以数据库 file_path 为准，不能用当前 user.dir 重新拼接。
            Path filePath = Paths.get(fileRecord.getFilePath()).toAbsolutePath().normalize();
            String physicalPath = filePath.toString();
            if (!fileStorage.exists(physicalPath)) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            String contentType = Files.probeContentType(filePath);
            response.setContentType(contentType != null ? contentType : "application/octet-stream");
            response.setHeader("Content-Disposition", "inline; filename*=UTF-8''" +
                java.net.URLEncoder.encode(filePath.getFileName().toString(), java.nio.charset.StandardCharsets.UTF_8));
            response.setContentLengthLong(fileStorage.size(physicalPath));
            try (InputStream is = fileStorage.open(physicalPath)) {
                is.transferTo(response.getOutputStream());
            }
            response.getOutputStream().flush();
        } catch (Exception e) {
            log.error("文件预览失败: path={}", path, e);
            response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * 文件下载
     * GET /admin/file_upload/download
     */
    @GetMapping("/download")
    public void download(@RequestParam String path, jakarta.servlet.http.HttpServletResponse response) {
        try {
            // 安全整改（SEC-29-04）：补授权校验，并与 preview 端点完全对齐。
            //
            // 此前本方法只有路径根校验、没有归属校验，而同类 preview 在 C-03 整改时已加
            // canDownload —— 两者的差别只是「inline 读」与「attachment 下载」，
            // 没有理由后者反而更宽松。任何登录用户只要拿到（或从别处泄露得到）存储根内的
            // 相对路径就能下载他人文件，属水平越权（IDOR）。物理名是 UUID 不可枚举，
            // 那是缓解不是豁免。
            //
            // 另一个必须对齐的点：preview 先 URLDecoder.decode 再反查，本方法此前没有解码，
            // 而 file_href 落库时是把空格替换成 %20 的（见上传处的 buildRelativePath），
            // 不解码会让带空格的文件名查不到记录 —— 校验口径必须与入库口径一致，
            // 否则修好越权却顺手把正常下载打成 404。
            //
            // 最后，实际吐出的文件改以数据库 file_path 为准（与 preview 同一做法）：
            // 若仍按请求参数拼物理路径，就存在「校验的是记录 A、吐出的是路径 B」的
            // 检查与使用不一致（TOCTOU 类）缺口。以库内路径为准，校验对象与服务对象必然同一个。
            String decodedPath = java.net.URLDecoder.decode(path, java.nio.charset.StandardCharsets.UTF_8);
            String relPath = decodedPath.startsWith("/") || decodedPath.startsWith("\\")
                    ? decodedPath.substring(1) : decodedPath;

            FeFileManagerPO fileRecord = fileManagerMapper.selectLatestByFileHref(decodedPath);
            if (fileRecord == null) {
                // 兼容前端两种口径（带前导 / 与不带）
                fileRecord = fileManagerMapper.selectLatestByFileHref(relPath);
            }
            if (fileRecord == null || fileRecord.getFilePath() == null) {
                log.warn("下载请求未匹配到文件记录，已拒绝: userId={}", LoginHelper.getUserIdStr());
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            String userId = LoginHelper.getUserIdStr();
            if (!authShareService.canDownload(fileRecord.getId(), userId)) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            // 以数据库记录的真实物理路径为准（运行目录可能随 IDE/部署方式变化，
            // 不能用当前 user.dir 重新拼接）；仍过一遍 resolveWithinRoot 收口到存储根内做纵深防御
            // ——该方法内部是 root.resolve(x).normalize() 后判 startsWith(root)，
            // 传绝对路径同样会被根校验拦住，库内路径被写脏也出不了存储根。
            String fullPath = SecurityPathUtils.resolveWithinRoot(fileStorage.basePath(),
                    Paths.get(fileRecord.getFilePath()).toAbsolutePath().normalize().toString());
            if (!fileStorage.exists(fullPath)) {
                response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            String fileName = new File(fullPath).getName();
            response.setContentType("application/octet-stream");
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + java.net.URLEncoder.encode(fileName, "UTF-8"));
            response.setHeader("Content-Length", String.valueOf(fileStorage.size(fullPath)));

            try (InputStream is = fileStorage.open(fullPath);
                 OutputStream os = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = is.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
                os.flush();
            }
        } catch (Exception e) {
            log.error("文件下载失败", e);
        }
    }

    /** 20261018-chenweihua-安全整改（L-4）：收敛到公共实现，原私有副本会返回带路径分隔符的「后缀」 */
    private String extractSuffix(String filename) {
        return FileSecurityValidator.extractSuffix(filename);
    }

    private String guessFileType(String suffix) {
        return switch (suffix.toLowerCase()) {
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
}