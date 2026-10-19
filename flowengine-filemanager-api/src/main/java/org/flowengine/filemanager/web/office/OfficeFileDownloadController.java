package org.flowengine.filemanager.web.office;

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
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * 20260405-Office 文件下载控制器
 * <p>
 * 20261017-安全整改（F-03）：原实现仅做路径穿越防护，无身份与归属校验，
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
     * <p>20261019-安全加固（SEC-06-01）：<b>订正上方原注释中一处不成立的描述</b>。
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
     * 20261019-安全加固（SEC-06-01）：兜底密钥字面量，仅用于判断当前是否仍在用公开默认值。
     */
    private static final String PUBLIC_FALLBACK_SECRET = "flowengine-preview-local-dev-only";

    /**
     * 20261019-安全加固（SEC-06-01）：仍在用公开兜底密钥时启动即告警。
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

    private final FeFileManagerMapper fileManagerMapper;

    public OfficeFileDownloadController(FeFileManagerMapper fileManagerMapper) {
        this.fileManagerMapper = fileManagerMapper;
    }

    /**
     * 20260405-下载 Office 文件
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
            Path path;
            if (StrUtil.isNotBlank(fileBasePath)) {
                path = Paths.get(fileBasePath, safePath);
            } else {
                path = Paths.get(safePath);
            }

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
     * 20260405-获取文件信息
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

            Path path;
            if (StrUtil.isNotBlank(fileBasePath)) {
                path = Paths.get(fileBasePath, safePath);
            } else {
                path = Paths.get(safePath);
            }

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
     * 访问判定：签名通道优先；否则要求登录 + 文件归属（创建者本人或持权限码）。
     */
    private boolean checkAccess(String safePath, String sign, Long expires) {
        if (StrUtil.isNotBlank(sign) && expires != null) {
            return verifySign(safePath, sign, expires);
        }
        if (!StpUtil.isLogin()) {
            return false;
        }
        FeFileManagerPO record = fileManagerMapper.selectLatestByFilePath(safePath);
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
        if (StrUtil.isBlank(signSecret)) {
            log.error("flowengine.preview.token-secret 未配置，签名通道不可用");
            return false;
        }
        if (expires != null && expires < System.currentTimeMillis() / 1000) {
            log.warn("Office下载签名已过期: expires={}", expires);
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((safePath + ":" + expires).getBytes(StandardCharsets.UTF_8));
            String expected = HexFormat.of().formatHex(digest);
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    sign.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.error("Office下载验签失败: {}", e.getMessage());
            return false;
        }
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
