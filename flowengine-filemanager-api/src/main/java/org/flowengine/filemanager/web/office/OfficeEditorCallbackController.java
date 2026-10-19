package org.flowengine.filemanager.web.office;

import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.HttpBodyUtils;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeCallbackDTO;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeService;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeUtil;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecordRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 20260405-Office 编辑器回调控制器
 * 处理 OnlyOffice Document Server 的回调请求
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office/callback")
@Tag(name = "Office回调处理", description = "OnlyOffice文档服务器回调接口")
public class OfficeEditorCallbackController {

    private final OnlyOfficeService onlyOfficeService;
    private final OnlyOfficeUtil onlyOfficeUtil;
    private final FileRecordRepository fileRecordRepository;
    /** 20261005-chenweihua：文件存储端口，统一落盘/删除入口 */
    private final FileStorage fileStorage;
    /** 20261018-chenweihua-安全加固（M-11）：回调回源下载的字节上限 */
    private final int maxDownloadSize;

    public OfficeEditorCallbackController(OnlyOfficeService onlyOfficeService,
                                       OnlyOfficeUtil onlyOfficeUtil,
                                       FileRecordRepository fileRecordRepository,
                                       FileStorage fileStorage,
                                       @Value("${flowengine.onlyoffice.max-callback-download-size:52428800}")
                                       int maxDownloadSize) {
        this.onlyOfficeService = onlyOfficeService;
        this.onlyOfficeUtil = onlyOfficeUtil;
        this.fileRecordRepository = fileRecordRepository;
        this.fileStorage = fileStorage;
        this.maxDownloadSize = maxDownloadSize;
    }

    /**
     * 20260405-回调处理(POST方式)
     * 20260907-chenweihua-安全加固：修复CODE-H5，删除重复的callback方法，保留现代的callbackPost方法
     */
    @PostMapping
    @Operation(summary = "OnlyOffice回调接口", description = "文档服务器保存文档时回调此接口")
    public Map<String, Object> callback(@RequestBody Map<String, Object> requestData,
                                            @RequestParam(required = false) String key,
                                            @RequestParam(required = false) String fileId,
                                            @RequestParam(required = false) String fileName,
                                            @RequestParam(required = false) String fileType,
                                            @RequestParam(required = false) String userAccessToken,
                                            @RequestParam(required = false) String userAuthToken,
                                            @RequestParam(required = false) Integer tempFileType,
                                            @RequestParam(required = false) String userAddress) {

        Map<String, Object> result = new HashMap<>();

        // 20261017-chenweihua-安全加固（N-02，审计报告 P0）：补 OnlyOffice JWT 校验。
        // 根因：OnlyOfficeConfigBuilder#buildConfiguration 在 isTokenEnabled() 为真时
        // 已经用同一份 jwtSecret 给 DS 下发了 config.token（出站签名），但入站回调
        // 从未被调用到 —— 当时 verifyToken 确实是零调用点。于是任何登录用户都能
        // 伪造 status=2 + 任意 url 的回调，让服务端回源下载并落盘（SSRF → 任意文件写）。
        //
        // 20261018-chenweihua-订正注释（本段此前仍写着「全项目零调用点」，而调用就在下方
        // 若干行，是过时描述，会让后续维护者误判该守卫仍然失效而重复加固）：
        // 现状是 verifyToken 有且仅有下面这一处调用点，由 require-callback-token 决定是否强制。
        //
        // 20261018-改为由 require-callback-token 控制是否强制：
        // 原写法「isTokenEnabled() 为真就校验」隐含假设「本端有密钥 ⇒ DS 一定会回传 token」，
        // 但那只在 DS 侧也开了 token 时成立。DS 没开时回调体里没有 token 字段，
        // 一旦强制校验会把所有保存回调拒掉，表现为「文档编辑后存不进去」。
        // 因此这里：强制开关关闭时放行但**显式告警**，把「没在校验」这件事留在日志里，
        // 而不是让它静默失效。
        //
        // 【残留风险 P1 / SEC-14-01，如实说明，不静默降级】
        //   require-callback-token 默认 false 时回调不做签名校验，任何已登录用户都能伪造
        //   status=2 + url 触发回源下载落盘。该默认值写法合规（带默认值 + 环境变量覆盖），
        //   但默认值本身选择的是「不校验」。因入站 token 取决于 DS 侧是否开启，
        //   单改本端默认值会打断未配置 DS 密钥的集成，故不在代码层强制改默认值；
        //   闭合该风险需 DS 与本端配同一密钥并在 DS 侧开启 token，
        //   再设 ONLYOFFICE_REQUIRE_CALLBACK_TOKEN=true（改动方式见 application.yml 该段注释）。
        if (onlyOfficeUtil.isCallbackTokenRequired()) {
            String callbackToken = extractCallbackToken(requestData);
            if (!onlyOfficeUtil.verifyToken(callbackToken)) {
                log.warn("[OnlyOffice回调] JWT 校验失败，拒绝处理: key={}, fileId={}, 是否带token={}",
                        key, fileId, StrUtil.isNotBlank(callbackToken));
                result.put("error", 1);
                result.put("code", "1");
                result.put("message", "回调鉴权失败");
                return result;
            }
        } else if (onlyOfficeUtil.isTokenEnabled()) {
            // 出站能签名、入站没开强制：这是可用的集成配置，但入站确实没有签名保护。
            // 首次命中时打一条醒目日志，便于排查时一眼看出回调链路缺了哪一环。
            log.warn("[OnlyOffice回调] 本端已配置 jwtSecret（出站签名已启用），"
                            + "但 require-callback-token=false，入站回调不做 JWT 校验。"
                            + "此时已登录用户可伪造回调触发回源下载落盘。"
                            + "若需关闭该风险，请在 Document Server 侧用同一密钥开启 token 后，"
                            + "将 ONLYOFFICE_REQUIRE_CALLBACK_TOKEN 设为 true。key={}, fileId={}",
                    key, fileId);
        }

        try {
            log.info("OnlyOffice POST回调请求: key={}, fileId={}", key, fileId);

            // 构建回调数据
            OfficeCallbackDTO callbackData = OfficeCallbackDTO.builder()
                    .status(requestData.get("status") != null ? ((Number) requestData.get("status")).intValue() : null)
                    .key(key)
                    .url((String) requestData.get("url"))
                    .fileId(fileId)
                    .fileName(fileName)
                    .fileType(fileType)
                    .userAccessToken(userAccessToken)
                    .userAuthToken(userAuthToken)
                    .tempFileType(tempFileType)
                    .userAddress(userAddress)
                    .build();

            // 处理回调
            int resultCode = processCallback(callbackData);

            result.put("error", resultCode);
            if (resultCode == 0) {
                result.put("code", "0");
                result.put("message", "成功");
            } else {
                result.put("code", "1");
                result.put("message", "失败");
            }

        } catch (Exception e) {
            log.error("OnlyOffice POST回调处理异常", e);
            result.put("error", 1);
            result.put("code", "1");
            result.put("message", "处理异常: " + e.getMessage());
        }

        return result;
    }

    /**
     * 处理回调
     */
    private int processCallback(OfficeCallbackDTO callbackData) {
        if (callbackData == null || callbackData.getStatus() == null) {
            return 1;
        }

        try {
            switch (callbackData.getStatus()) {
                case 1: // 正在编辑
                    return handleEditing(callbackData);
                case 2: // 文档已准备好保存
                    return handleReadyToSave(callbackData);
                case 4: // 文档已关闭无修改
                    return handleClosedNoChange(callbackData);
                case 6: // 文档正在编辑且已保存
                    return handleEditingAndSaved(callbackData);
                default:
                    return 0;
            }
        } catch (Exception e) {
            log.error("处理回调异常: key={}", callbackData.getKey(), e);
            return 1;
        }
    }

    /**
     * 处理正在编辑状态
     */
    private int handleEditing(OfficeCallbackDTO callbackData) {
        if (StrUtil.isNotBlank(callbackData.getFileId())) {
            onlyOfficeService.addFileEditSign(Long.parseLong(callbackData.getFileId()));
            log.info("文件开始编辑: fileId={}", callbackData.getFileId());
        }
        return 0;
    }

    /**
     * 处理准备保存状态
     */
    private int handleReadyToSave(OfficeCallbackDTO callbackData) throws Exception {
        if (StrUtil.isBlank(callbackData.getKey()) || StrUtil.isBlank(callbackData.getFileId())) {
            log.warn("回调参数不完整");
            return 1;
        }

        // 获取缓存的文件URL
        Object fileUrlObj = onlyOfficeService.getFileUrl(callbackData.getKey());
        if (fileUrlObj == null) {
            log.warn("文件URL缓存不存在: key={}", callbackData.getKey());
            return 1;
        }
        String fileUrl = fileUrlObj.toString();

        // 下载文件
        if (StrUtil.isBlank(callbackData.getUrl())) {
            log.warn("下载URL为空: key={}", callbackData.getKey());
            return 1;
        }

        // 下载并保存文件
        boolean downloadSuccess = downloadAndSaveFile(callbackData.getUrl(), fileUrl);
        if (!downloadSuccess) {
            return 1;
        }

        // 20261017-chenweihua-安全加固：原此处调用 executeCallbackMethod(callbackData)，
        // 按请求参数反射执行任意类任意方法，已随该方法一并删除。
        // 保存后的处理固定走下面两步，不接受外部指定实现类。

        // 更新文件版本
        updateFileVersion(callbackData.getFileId());

        // 清理缓存
        cleanupAfterSave(callbackData);

        return 0;
    }

    /**
     * 处理关闭无修改状态
     */
    private int handleClosedNoChange(OfficeCallbackDTO callbackData) {
        cleanupAfterSave(callbackData);
        return 0;
    }

    /**
     * 处理编辑并保存状态
     */
    private int handleEditingAndSaved(OfficeCallbackDTO callbackData) throws Exception {
        return handleReadyToSave(callbackData);
    }

    /**
     * 下载并保存文件
     */
    private boolean downloadAndSaveFile(String downloadUrl, String fileUrl) {
        HttpURLConnection connection = null;
        InputStream inputStream = null;

        try {
            // 20261018-chenweihua-安全加固（M-11）：downloadUrl 来自回调请求体，是不可信输入。
            // require-callback-token 默认为 false，此时任何登录用户都能伪造 status=2 +
            // 任意 url 让服务端回源下载并落盘。不校验主机就是把内网与云元数据一并敞开。
            onlyOfficeUtil.assertCallbackDownloadAllowed(downloadUrl);

            URL url = new URL(downloadUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(30000);
            connection.setReadTimeout(30000);
            connection.setRequestMethod("GET");
            // 20261018-chenweihua：HttpURLConnection 默认跟随重定向，
            // 一次指向 DS 主机的合法请求可以被 302 带到 127.0.0.1，绕开上面的主机校验
            connection.setInstanceFollowRedirects(false);

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                log.error("下载文件失败: HTTP {}", responseCode);
                return false;
            }

            inputStream = connection.getInputStream();

            // 20261018-chenweihua-安全加固（M-11）：原先直接把响应流交给 fileStorage.write，
            // 没有字节上限。伪造一个指向大文件的 url 就能把磁盘写满。
            // 读到上限 +1 字节用于判定超限；超限直接放弃本次下载，不落半个文件。
            byte[] content = HttpBodyUtils.readLimitedBytes(inputStream, maxDownloadSize);
            if (content.length > maxDownloadSize) {
                log.error("下载文件超过大小上限，已放弃: limit={} bytes, fileUrl={}", maxDownloadSize, fileUrl);
                return false;
            }

            // 20261005-chenweihua：落盘改走存储端口（自动创建父目录），下载流由本方法负责关闭
            fileStorage.write(new ByteArrayInputStream(content), fileUrl);

            log.info("文件下载并保存成功: fileUrl={}, bytes={}", fileUrl, content.length);
            return true;

        } catch (Exception e) {
            log.error("下载并保存文件异常: downloadUrl={}, fileUrl={}", downloadUrl, fileUrl, e);
            return false;
        } finally {
            closeQuietly(inputStream);
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /**
     * 20261017-chenweihua-安全加固（N-02）：从回调请求中取出 Document Server 回传的 JWT。
     * <p>OnlyOffice 的回调约定是把 token 放在 POST body 的 {@code token} 字段；
     * 部分部署/反向代理改用 {@code Authorization: Bearer xxx} 头，故两处都取，取到即用。
     *
     * @param requestData 回调请求体
     * @return token 原文；未携带时返回空串，交由 {@code verifyToken} 判定为失败
     */
    private String extractCallbackToken(Map<String, Object> requestData) {
        Object bodyToken = requestData == null ? null : requestData.get("token");
        if (bodyToken instanceof String && StrUtil.isNotBlank((String) bodyToken)) {
            return ((String) bodyToken).trim();
        }
        // 兼容 Authorization 头（Bearer 前缀可选）。取不到时返回空串，由 verifyToken 判失败。
        HttpServletRequest request = ServletUtils.getRequest();
        String header = request == null ? null : request.getHeader("Authorization");
        if (StrUtil.isBlank(header)) {
            return "";
        }
        return StrUtil.removePrefixIgnoreCase(header.trim(), "Bearer ").trim();
    }

    /**
     * 20261017-chenweihua-安全加固：原 executeCallbackMethod(反射执行 callbackMethod 参数指定的任意类任意方法) 已整体删除。
     *
     * <p>删除原因：callbackMethod 是裸 {@code @RequestParam}，未经任何白名单即流入
     * {@code Class.forName(className).newDeclaredConstructor().newInstance()} +
     * {@code getMethod(methodName, Map.class).invoke(...)}，
     * 构成「任意类实例化 + 任意 public 方法调用」原语；项目 classpath 上的
     * Spring / Hutool / POI / Jackson 任一提供「public 无参构造 + (Map) 方法」的类都可被调用，
     * 部分类的构造器本身即产生副作用，构成登录态即可触发的 RCE。
     *
     * <p>该能力无正当调用方：OfficeEditorOpenDTO 中的默认值
     * 「org.flowengine.filemanager.web.office.OfficeEditorCallbackController.onFileSaved」
     * 指向本类并不存在的方法，属从未生效的死配置。
     * 保存后的处理由本类 updateFileVersion / cleanupAfterSave 固定完成，不接受外部指定实现类。
     */

    /**
     * 更新文件版本号
     */
    private void updateFileVersion(String fileId) {
        try {
            Optional<FileRecord> fileOpt = fileRecordRepository.findById(Long.parseLong(fileId));
            if (fileOpt.isPresent()) {
                FileRecord fileRecord = fileOpt.get();
                fileRecord.setVersionNum(fileRecord.getVersionNum() + 1);
                fileRecord.setUpdateTime(LocalDateTime.now());
                fileRecordRepository.save(fileRecord);
                log.info("文件版本更新: fileId={}, newVersion={}", fileId, fileRecord.getVersionNum());
            }
        } catch (Exception e) {
            log.error("更新文件版本异常: fileId={}", fileId, e);
        }
    }

    /**
     * 保存后清理缓存
     */
    private void cleanupAfterSave(OfficeCallbackDTO callbackData) {
        try {
            // 删除缓存的URL
            if (StrUtil.isNotBlank(callbackData.getKey())) {
                onlyOfficeService.delFileUrl(callbackData.getKey());
                onlyOfficeService.delTempFileUrl(callbackData.getKey());
            }

            // 删除编辑锁
            if (StrUtil.isNotBlank(callbackData.getFileId())) {
                onlyOfficeService.delFileEditSign(Long.parseLong(callbackData.getFileId()));
                onlyOfficeService.delFileKey(Long.parseLong(callbackData.getFileId()));
            }

            // 如果是临时文件，删除原文件
            if (callbackData.getTempFileType() != null && callbackData.getTempFileType() == 1) {
                Object tempUrl = onlyOfficeService.getTempFileUrl(callbackData.getKey());
                if (tempUrl != null) {
                    // 20261005-chenweihua：删除改走存储端口（文件不存在视为成功）
                    fileStorage.delete(tempUrl.toString());
                    log.info("临时文件已删除: {}", tempUrl);
                }
            }

        } catch (Exception e) {
            log.error("清理缓存异常", e);
        }
    }

    /**
     * 文件保存后的回调方法
     */
    public Map<String, Object> onFileSaved(Map<String, String> params) {
        Map<String, Object> result = new HashMap<>();
        try {
            String fileId = params.get("fileId");
            log.info("文件保存回调触发: fileId={}", fileId);

            // 更新文件版本
            updateFileVersion(fileId);

            result.put("code", "0");
            result.put("message", "成功");
        } catch (Exception e) {
            log.error("文件保存回调处理异常", e);
            result.put("code", "1");
            result.put("message", "失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 关闭流
     */
    private void closeQuietly(Closeable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (IOException ignored) {
            }
        }
    }
}
