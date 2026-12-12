package org.flowengine.filemanager.web.office;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.annotation.PostConstruct;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDocumentFileService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDownloadSigner;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 文件下载控制器
 * <p>
 * 03）：原实现仅做路径穿越防护，无身份与归属校验，
 * 任意登录用户可遍历路径下载任意文件（含他人附件）。现改为双通道：
 * <ol>
 *   <li><b>签名通道</b>（OnlyOffice Document Server 回源）：URL 携带 sign+expires，
 *       HMAC-SHA256(filePath:expires) 验签通过且未过期即放行，服务端签发；</li>
 *   <li><b>用户通道</b>：必须登录，且 filePath 能在 fe_file_manager 反查到记录，
 *      记录创建者必须是当前用户，或持 {@code file:office:download} 权限（管理员）；</li>
 * </ol>
 * 反查不到记录的路径一律拒绝（文件中心之外的文件不出血）。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office-download")
@Tag(name = "Office文件下载", description = "Office相关文件下载接口")
public class OfficeFileDownloadController {

    /** 允许免登录下载的权限码（管理员/集成方按菜单授权） */
    private static final String OFFICE_DOWNLOAD_PERM = "file:office:download";

    @Value("${flowengine.onlyoffice.file-base-path:}")
    private String fileBasePath;

    /**
     * 签名密钥。复用预览 token 的密钥配置（同域文件访问）。
     *
     * <p>：<b>订正上方原注释中一处不成立的描述</b>。
     * 原注释称「缺配置时验签通道整体不可用（只记 error 拒绝放行）」——
     * 那只在配置为<b>空值</b>时成立，而此处兜底值非空，
     * {@link #verifySign} 里的 {@code StrUtil.isBlank} 分支<b>永远不会触发</b>。
     * 实际生效的是源码里的公开常量：能读到本仓库的人都能用它算出任意 path 的合法下载签名。
     *
     * <p>与 {@code FeFilePreviewService.warnIfUsingPublicFallbackSecret()} 一并处理：
     * 保留兜底默认值（开箱即用、不强制），但在启动时把「正在用公开密钥」这件事明确打进日志。
     */
    @Value("${flowengine.preview.token-secret:flowengine-preview-local-dev-only}")
    private String signSecret;

    /**
     * 06-01）：兜底密钥字面量，仅用于判断当前是否仍在用公开默认值。
     */
    private static final String PUBLIC_FALLBACK_SECRET = "flowengine-preview-local-dev-only";

    /**
     * 06-01）：仍在用公开兜底密钥时启动即告警。
     *
     * <p>该密钥直接参与本控制器的下载签名验签，是<b>已确认被鉴权链路消费</b>的凭据。
     * 与预览侧共用同一配置键，因此同一份配置、同一处告警即可覆盖两个消费点。
     */
    @PostConstruct
    public void warnIfUsingPublicFallbackSecret() {
        if (PUBLIC_FALLBACK_SECRET.equals(signSecret)) {
            log.warn("""
                    [SEC-06-01] flowengine.preview.token-secret 仍在使用源码内的公开兜底值。
                      该密钥参与 /fe/file/office-download 的下载签名验签，任何能读取本仓库的人都可
                      据此伪造任意文件路径的合法签名，从而免登录下载受控文件。
                      处置：部署时注入强随机值，例如
                        export FLOWENGINE_PREVIEW_TOKEN_SECRET=$(openssl rand -hex 32)
                      本应用不会强制要求该配置 —— 是否更换由部署方决定。""");
        }
    }

    private final FeFileQueryService queryService;

    /**
     * 文档回源读取服务（验签 + 定位物理文件）。
     *
     * <p>新增 {@code /document} 端点的实现方，替代原先「把物理路径当参数传」的做法：
     * 路径是部署相关的（本地磁盘是绝对路径、对象存储是对象键），
     * 拿路径当签名对象与请求参数，等于把部署形态泄漏进协议，
     * 而且绝对路径还会被 {@link #sanitizeFilePath} 的根目录校验直接拒掉。</p>
     */
    private final OfficeDocumentFileService documentFileService;

    /** 签名器，签发与校验共用同一实现。 */
    private final OfficeDownloadSigner downloadSigner;

    public OfficeFileDownloadController(FeFileQueryService queryService,
                                        OfficeDocumentFileService documentFileService,
                                        OfficeDownloadSigner downloadSigner) {
        this.queryService = queryService;
        this.documentFileService = documentFileService;
        this.downloadSigner = downloadSigner;
    }

    /**
     * Office 文件
     */
    @GetMapping("/download")
    @Operation(summary = "下载Office文件", description = "下载Office文件供OnlyOffice编辑器使用")
    public ResponseEntity<Resource> downloadFile(
            @Parameter(description = "文件路径") @RequestParam String filePath,
            @Parameter(description = "文件类型") @RequestParam(required = false) String fileType,
            @Parameter(description = "权限类型: 1-读取, 2-编辑") @RequestParam(required = false, defaultValue = "1") Integer authType,
            @Parameter(description = "签名通道：HMAC 签名") @RequestParam(required = false) String sign,
            @Parameter(description = "签名通道：过期时间戳(秒)") @RequestParam(required = false) Long expires) {

        try {
            // 安全检查: 防止路径遍历
            String safePath = sanitizeFilePath(filePath);
            if (safePath == null) {
                return ResponseEntity.badRequest().build();
            }

            // 鉴权：签名通道（OnlyOffice 回源）或 登录 + 归属校验
            if (!checkAccess(safePath, sign, expires)) {
                log.warn("Office文件下载被拒绝: path={}", safePath);
                return ResponseEntity.status(403).build();
            }

            // 解析文件路径
            Path path = resolveStoragePath(safePath);

            File file = path.toFile();
            if (!file.exists() || !file.isFile()) {
                log.warn("文件不存在: {}", path);
                return ResponseEntity.notFound().build();
            }

            // 获取文件名
            String fileName = file.getName();

            // 设置响应头
            Resource resource = new FileSystemResource(file);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(getMediaType(fileName));
            headers.setContentDispositionFormData("attachment", fileName);
            headers.setContentLength(file.length());

            log.info("Office文件下载成功: path={}, size={}", path, file.length());
            return ResponseEntity.ok().headers(headers).body(resource);

        } catch (Exception e) {
            log.error("下载Office文件异常: filePath={}", filePath, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * 新增：按 fileId + 签名下载文档，供 OnlyOffice Document Server 回源。
     *
     * <p><b>为什么单独开一个端点，而不是复用上面按 filePath 的那个</b>：</p>
     * <ol>
     *   <li>DS 回调过来的是<b>服务器到服务器</b>的请求，不带浏览器登录态，
     *       只能靠签名证明请求合法；</li>
     *   <li>而 filePath 是部署相关的形态（本地磁盘是绝对路径、对象存储是对象键），
     *       拿它当请求参数与签名对象，等于把部署形态写进了协议；</li>
     *   <li>更直接的问题是 {@link #sanitizeFilePath} 会拒绝绝对路径
     *       （未配 fileBasePath 时连含分隔符的相对路径也拒），
     *       于是「把物理路径传回去」这条路根本走不通。</li>
     * </ol>
     * 改成传 fileId：文件 ID 是雪花 ID，天然不含路径分隔符、没有路径穿越面，
     * 物理路径由服务端按文件元数据自行解析，两端不会解析出不同结果。</p>
     *
     * <p>鉴权：签名 subject 为 {@code fileId:&lt;id&gt;}，
     * 与 {@code OfficeDocumentFileService} 的签发侧一致。</p>
     *
     * <p><b> {@code @SaIgnore}</b>：这个端点是<b>服务器到服务器</b>的通道
     * —— DS 回源时带的是文件签名，不带浏览器登录态。而 {@code security.excludes}
     * 按 F-01 安全整改的要求已经不再整段排除业务前缀，全局 Sa-Token 拦截器
     * 会把这条请求挡在门外 ⇒ DS 拿到的是框架级的 401「认证失败，无法访问系统资源」，
     * 而不是本控制器自己的校验结论。
     * 表现是：编辑器窗口能打开，但文档内容永远加载不出来（DS 拉不到文件）。</p>
     *
     * <p>为什么可以放行：<b>签名本身就是这个端点的鉴权</b> ——
     * {@code sign} 是服务端用密钥对 {@code fileId:expires} 做的 HMAC-SHA256，
     * {@code expires} 限制有效期，验签不过或过期一律拒绝（见
     * {@code OfficeDownloadSigner}）。所以这里不需要登录态，
     * 也不需要把路径加进 {@code security.excludes}（按 F-01 的口径，
     * 个别端点要匿名访问就逐方法标 {@code @SaIgnore} 并写清理由）。</p>
     */
    @SaIgnore
    @GetMapping("/document")
    @Operation(summary = "下载Office文档供DS回源", description = "按文件ID与签名下载Office文档，供OnlyOffice Document Server回源使用")
    public ResponseEntity<Resource> downloadDocument(
            @Parameter(description = "文件ID") @RequestParam Long fileId,
            @Parameter(description = "签名") @RequestParam String sign,
            @Parameter(description = "过期时间戳(秒)") @RequestParam Long expires) {

        try {
            String physicalPath = documentFileService.resolveDocumentPath(fileId, sign, expires);
            File file = new File(physicalPath);
            String fileName = file.getName();

            Resource resource = new FileSystemResource(file);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(getMediaType(fileName));
            headers.setContentDispositionFormData("attachment", fileName);
            headers.setContentLength(file.length());

            log.info("Office文档回源成功: fileId={}, size={}", fileId, file.length());
            return ResponseEntity.ok().headers(headers).body(resource);

        } catch (ServiceException e) {
            // 签名无效 / 文件不存在属于「请求不成立」，返回 403 让 DS 明确知道拉不到，
            // 而不是 500 让它以为是服务端故障反复重试。
            log.warn("Office文档回源被拒绝: fileId={}, reason={}", fileId, e.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            log.error("Office文档回源异常: fileId={}", fileId, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     */
    @GetMapping("/info")
    @Operation(summary = "获取文件信息", description = "获取文件信息供OnlyOffice使用")
    public R<FileInfo> getFileInfo(
            @Parameter(description = "文件路径") @RequestParam String filePath) {

        try {
            String safePath = sanitizeFilePath(filePath);
            if (safePath == null) {
                return R.fail("无效的文件路径");
            }

            if (!StpUtil.isLogin() || !checkAccess(safePath, null, null)) {
                return R.fail(403, "无权访问该文件");
            }

            Path path = resolveStoragePath(safePath);

            File file = path.toFile();
            if (!file.exists() || !file.isFile()) {
                return R.fail("文件不存在");
            }

            FileInfo info = new FileInfo();
            info.setName(file.getName());
            info.setPath(path.toString());
            info.setSize(file.length());
            info.setLastModified(file.lastModified());

            return R.ok(info);

        } catch (Exception e) {
            log.error("获取文件信息异常: filePath={}", filePath, e);
            return R.fail("获取文件信息失败: " + e.getMessage());
        }
    }

    /**
     * 解析待读取的物理路径，download 与 info 两处共用同一口径。
     *
     * <p>配置了 fileBasePath 时，{@link #sanitizeFilePath} 经
     * {@code SecurityPathUtils.resolveWithinRoot} 返回的 safePath 已经是
     * <b>根目录内的归一化绝对路径</b>。原实现再做 {@code Paths.get(fileBasePath, safePath)}
     * 属于二次拼接：Windows 上盘符出现在路径中段必抛 InvalidPathException，
     * Linux 上拼出「根/根/...」双路径恒 404。现改为把绝对 safePath 相对化
     * （relativize 等价于剥离前导分隔符/盘符）后 resolve 回根目录，
     * normalize 后再次校验必须仍落在根内——穿越防护不弱于原口径（等价加强）。
     */
    private Path resolveStoragePath(String safePath) {
        if (StrUtil.isBlank(fileBasePath)) {
            return Paths.get(safePath);
        }
        Path base = Paths.get(fileBasePath).toAbsolutePath().normalize();
        Path candidate = Paths.get(safePath);
        Path relative = candidate.isAbsolute() ? base.relativize(candidate) : candidate;
        Path resolved = base.resolve(relative).normalize();
        if (!resolved.startsWith(base)) {
            throw new IllegalArgumentException("非法的文件路径，禁止访问根目录之外的位置: " + safePath);
        }
        return resolved;
    }

    /**
     * 访问判定：签名通道优先；否则要求登录 + 文件归属（创建者本人或持权限码）。
     */
    private boolean checkAccess(String safePath, String sign, Long expires) {
        if (StrUtil.isNotBlank(sign) && expires != null) {
            return verifySign(safePath, sign, expires);
        }
        if (!StpUtil.isLogin()) {
            return false;
        }
        FileLibrary record = queryService.findLatestByFilePath(safePath);
        if (record == null) {
            // 文件中心之外的路径（如历史遗留附件）不开放下载，防止任意文件读取
            return false;
        }
        String me = LoginHelper.getUserIdStr();
        if (me != null && me.equals(record.getCreateBy())) {
            return true;
        }
        return StpUtil.hasPermission(OFFICE_DOWNLOAD_PERM) || LoginHelper.isSuperAdmin();
    }

    /**
     * 验签：HMAC-SHA256(filePath + ":" + expires)，常量时间比较，附带过期校验。
     */
    private boolean verifySign(String safePath, String sign, Long expires) {
        // 验签实现收敛到 OfficeDownloadSigner。
        //
        // 原来这里自己算一遍 HMAC，而签发方（构建 document.url 的地方）也算一遍 ——
        // 两份实现只要有一处改了算法或拼接顺序，表现就是「文档打得开、下载永远 403」，
        // 且没有任何报错线索指向签名。收敛到一处后只有一份实现可改。
        return downloadSigner.verify(safePath, sign, expires);
    }

    /**
     * 安全检查: 防止路径遍历攻击
     * <p>2026-09-26 加固（Semgrep CUSTOM_INJECTION-2）：原实现用字符串 replace("..","") 可被
     * {@code ....//} 等方式绕过，且绝对路径分支未做任何校验。现统一收敛到
     * {@link SecurityPathUtils#resolveWithinRoot} 的归一化根内校验。</p>
     */
    private String sanitizeFilePath(String filePath) {
        if (StrUtil.isBlank(filePath)) {
            return null;
        }
        try {
            if (StrUtil.isNotBlank(fileBasePath)) {
                // 配置了文件根目录：无论相对路径还是绝对路径，均归一化并校验必须位于根目录内，
                // 阻断 ../ 穿越与跨根绝对路径读取。
                return SecurityPathUtils.resolveWithinRoot(fileBasePath, filePath);
            }
            // 未配置根目录：仅放行不含路径分隔符与穿越片段的相对路径，
            // 拒绝绝对路径与 ..\.. 逃逸，防止任意文件读取。
            if (Paths.get(filePath).isAbsolute()
                    || filePath.contains("..") || filePath.contains("\\") || filePath.startsWith("/")) {
                log.warn("非法文件路径已被拒绝: {}", filePath);
                return null;
            }
            return filePath;
        } catch (Exception e) {
            log.warn("非法文件路径已被拒绝: {}", filePath);
            return null;
        }
    }

    /**
     * 获取文件媒体类型
     */
    private MediaType getMediaType(String fileName) {
        String extension = StrUtil.subAfter(fileName, ".", false).toLowerCase();
        return switch (extension) {
            case "doc", "docx" -> MediaType.parseMediaType("application/msword");
            case "xls", "xlsx" -> MediaType.parseMediaType("application/vnd.ms-excel");
            case "ppt", "pptx" -> MediaType.parseMediaType("application/vnd.ms-powerpoint");
            case "pdf" -> MediaType.APPLICATION_PDF;
            case "txt" -> MediaType.TEXT_PLAIN;
            case "rtf" -> MediaType.parseMediaType("application/rtf");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    /**
     * 文件信息 DTO
     */
    public static class FileInfo {
        private String name;
        private String path;
        private long size;
        private long lastModified;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getPath() {
            return path;
        }

        public void setPath(String path) {
            this.path = path;
        }

        public long getSize() {
            return size;
        }

        public void setSize(long size) {
            this.size = size;
        }

        public long getLastModified() {
            return lastModified;
        }

        public void setLastModified(long lastModified) {
            this.lastModified = lastModified;
        }
    }
}
