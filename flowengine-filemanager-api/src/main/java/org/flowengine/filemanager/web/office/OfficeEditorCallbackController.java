package org.flowengine.filemanager.web.office;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.HttpBodyUtils;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeCallbackDTO;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeService;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeUtil;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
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
    /**
     * 20261026-chenweihua-改：文件<b>主表</b>仓储（fe_file_manager）。
     * 原先注入的是 {@code FileRecordRepository}（操作日志表 fe_file_record），
     * 用文件 id 去查它必然查不到 ⇒ 版本号从未 +1。详见 {@link #updateFileVersion}。
     */
    private final FileManagerRepository fileManagerRepository;
    /** 20261005-chenweihua：文件存储端口，统一落盘/删除入口 */
    private final FileStorage fileStorage;
    /** 20261115-chenweihua：P0-02 覆盖保存前归档旧内容，误保存可回滚 */
    private final org.flowengine.filemanager.application.filemanager.service.FeFileManagerEnhancedService fileManagerEnhancedService;
    /** 20261018-chenweihua-安全加固（M-11）：回调回源下载的字节上限 */
    private final int maxDownloadSize;

    /**
     * 20261026-chenweihua：回调侧写 {@code fe_file_manager.update_by} 时的兜底操作人标识。
     * DS 回调是服务器到服务器请求，正常情况下能从 Redis 取到真实编辑者；
     * 取不到时写这个明确的系统标识，而不是留空（留空会让「最后修改人」变成空白）。
     */
    private static final String SYSTEM_OPERATOR = "onlyoffice";

    public OfficeEditorCallbackController(OnlyOfficeService onlyOfficeService,
                                       OnlyOfficeUtil onlyOfficeUtil,
                                       FileManagerRepository fileManagerRepository,
                                       FileStorage fileStorage,
                                       org.flowengine.filemanager.application.filemanager.service.FeFileManagerEnhancedService fileManagerEnhancedService,
                                       @Value("${flowengine.onlyoffice.max-callback-download-size:52428800}")
                                       int maxDownloadSize) {
        this.onlyOfficeService = onlyOfficeService;
        this.onlyOfficeUtil = onlyOfficeUtil;
        this.fileManagerRepository = fileManagerRepository;
        this.fileStorage = fileStorage;
        this.fileManagerEnhancedService = fileManagerEnhancedService;
        this.maxDownloadSize = maxDownloadSize;
    }

    /**
     * 20260405-回调处理(POST方式)
     * 20260907-chenweihua-安全加固：修复CODE-H5，删除重复的callback方法，保留现代的callbackPost方法
     *
     * <p><b>20261025-chenweihua-补 {@code @SaIgnore}</b>：这是 OnlyOffice Document Server
     * 打过来的<b>服务器到服务器</b>回调，DS 不带 OA 的浏览器登录态。
     * 而 {@code security.excludes} 按 F-01 安全整改已不再整段排除业务前缀，
     * 全局 Sa-Token 拦截器会把这条回调挡在门外 ⇒ DS 收到框架级 401，
     * 保存永远失败（文档改完存不回去），而且日志里只有一句「认证失败」，看不出是哪一层挡的。</p>
     *
     * <p><b>为什么 {@code @SaIgnore} 之后要自己把关</b>：放行不等于敞开。
     * 方法体内补了一道与改造前<b>等强度</b>的闸：调用方必须满足
     * 「① 回调体/请求头带合法 DS JWT」或「② 本身是已登录的 OA 用户」之一，
     * 两个都不满足一律拒绝 —— 匿名攻击者拿不到的东西，改造前也拿不到。</p>
     */
    @SaIgnore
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
        } else {
            // 20261025-chenweihua：@SaIgnore 之后自己把关，强度与改造前持平。
            // 【为什么不能直接放行】改造前这条回调必须带 OA 登录态（Sa-Token 拦截器拦的），
            //   匿名调用者是进不来的。@SaIgnore 把拦截器摘掉后若不补这道闸，
            //   匿名者就能伪造 status=2 + url 触发回源下载落盘（SSRF → 任意文件写），
            //   那比改造前更松，属于用「修 bug」换来一个更严重的安全洞。
            // 【放行条件】① 回调体/Authorization 头带合法 DS JWT（DS 侧开了 token 时就是这个，
            //   DS 用同一份 jwt-secret 签名，verifyToken 只验签名、不挑 claim）；
            //   ② 调用方本身是已登录的 OA 用户（保持改造前「必须登录」这条底线）。
            String callbackToken = extractCallbackToken(requestData);
            boolean dsTokenValid = StrUtil.isNotBlank(callbackToken) && onlyOfficeUtil.verifyToken(callbackToken);
            boolean callerLoggedIn = LoginHelper.isLogin();
            if (!dsTokenValid && !callerLoggedIn) {
                log.warn("[OnlyOffice回调] 既无有效 DS JWT 也未登录，拒绝处理: key={}, fileId={}, 是否带token={}",
                        key, fileId, StrUtil.isNotBlank(callbackToken));
                result.put("error", 1);
                result.put("code", "1");
                result.put("message", "回调鉴权失败");
                return result;
            }
            if (onlyOfficeUtil.isTokenEnabled()) {
                // 出站能签名、入站没开强制：这是可用的集成配置，但入站确实没有签名保护。
                // 首次命中时打一条醒目日志，便于排查时一眼看出回调链路缺了哪一环。
                log.warn("[OnlyOffice回调] 本端已配置 jwtSecret（出站签名已启用），"
                                + "但 require-callback-token=false，入站回调不做 JWT 校验。"
                                + "此时已登录用户可伪造回调触发回源下载落盘。"
                                + "若需关闭该风险，请在 Document Server 侧用同一密钥开启 token 后，"
                                + "将 ONLYOFFICE_REQUIRE_CALLBACK_TOKEN 设为 true。key={}, fileId={}",
                        key, fileId);
            }
        }

        try {
            // 20261026-chenweihua-补：把 status 一起打出来。
            // 【为什么要打】DS 的回调有 1/2/4/6 四种状态，而这四种在下面走的是完全不同的分支
            //   （1=编辑中、2=可保存（会话结束）、4=关闭无改动、6=强制保存（会话继续））。
            //   之前这行只打 key 与 fileId，于是「回调进来了但什么都没发生 / 保存失败」这两种情况
            //   在日志里长得一模一样 —— 排查时只能靠猜状态值是几。
            log.info("OnlyOffice POST回调请求: key={}, fileId={}, status={}",
                    key, fileId, requestData.get("status"));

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
                case 2: // 文档已准备好保存（会话就此结束）
                    return handleReadyToSave(callbackData, true);
                case 4: // 文档已关闭无修改
                    return handleClosedNoChange(callbackData);
                case 6: // 文档正在编辑且已保存（强制保存，会话继续）
                    return handleReadyToSave(callbackData, false);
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
     *
     * <p>20261025-chenweihua：不再续期独占编辑锁。</p>
     *
     * <p>独占编辑取消后（改为 DS 官方默认的协同编辑），服务端不再登记编辑锁，
     * 这里续期一个不存在的锁只是白白往 Redis 写一次。
     * 保留这个方法的骨架与返回码，是为了不改动回调的分发结构。</p>
     */
    private int handleEditing(OfficeCallbackDTO callbackData) {
        if (StrUtil.isNotBlank(callbackData.getFileId())) {
            log.info("文件开始编辑: fileId={}", callbackData.getFileId());
        }
        return 0;
    }

    /**
     * 处理准备保存状态
     *
     * <p>20261026-chenweihua-改：区分「保存完是否清会话映射」。
     * {@code status=2} 表示文档保存完毕、会话就此结束 ⇒ 可以清掉映射；
     * {@code status=6} 是 DS 的<b>强制保存</b>，<b>会话还在继续</b>
     * （用户可能接着改，DS 还会再发下一次强制保存）⇒ 这时把映射删掉，
     * 下一次强制保存就会因为「文件URL缓存不存在」直接失败 ⇒ 表现为
     * 「第一次改动存进去了，之后再改就再也存不进去」。</p>
     *
     * @param callbackData 回调数据
     * @param cleanupSession 保存完成后是否清理会话映射（status=2 传 true，status=6 传 false）
     */
    private int handleReadyToSave(OfficeCallbackDTO callbackData, boolean cleanupSession) throws Exception {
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

        // 20261115-chenweihua：P0-02 覆盖落盘前先归档旧内容（fe_file_version 历史快照）。
        // 归档失败必须拒绝本次保存（返回 1 由 DS 重试），否则旧内容被覆盖后永久丢失。
        try {
            Long archiveFileId = Long.parseLong(callbackData.getFileId());
            String editor = onlyOfficeService.getFileEditorUser(callbackData.getKey());
            fileManagerEnhancedService.archiveCurrentContent(archiveFileId, "在线编辑保存",
                    StrUtil.isBlank(editor) ? SYSTEM_OPERATOR : editor);
        } catch (Exception e) {
            log.error("保存前版本归档失败，拒绝覆盖: fileId={}", callbackData.getFileId(), e);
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

        // 更新文件版本（落到文件主表 fe_file_manager.version_num）
        updateFileVersion(callbackData.getFileId(), callbackData.getKey());

        // 清理缓存（仅在会话结束时做；强制保存时不清，否则下一次强制保存会失败）
        if (cleanupSession) {
            cleanupAfterSave(callbackData);
        }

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
     *
     * <p>20261026-chenweihua-改：DS 的强制保存（status=6）会话并未结束，
     * 因此走 {@code handleReadyToSave(callbackData, false)} —— 落盘照做，会话映射不清。</p>
     */
    private int handleEditingAndSaved(OfficeCallbackDTO callbackData) throws Exception {
        return handleReadyToSave(callbackData, false);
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
            //
            // 20261026-chenweihua-改：resolveCallbackDownloadUrl 做两件事 ——
            //   ① 校验（主机/协议/锚点，api-url 没配时退回 SsrfGuard）；
            //   ② 归位（同源代理部署下，DS 回传的地址带的是前端站点主机 + 代理前缀，
            //      这里把 DS 缓存路径抠出来、主机换成已配置的 DS 地址）。
            // 【为什么要归位而不是放行前端主机】放行就等于把「任意地址→回源→落盘」的 SSRF 原语
            //   交出去；归位之后后端<b>永远只向配置的 DS 主机</b>发请求，安全边界比原来更紧。
            String resolvedUrl = onlyOfficeUtil.resolveCallbackDownloadUrl(downloadUrl);

            URL url = new URL(resolvedUrl);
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
     *
     * <p><b>20261026-chenweihua-修：这里原先查的是错的那张表。</b></p>
     *
     * <p><b>原实现</b>：{@code fileRecordRepository.findById(fileId)} ⇒ 拿 {@code FileRecord}
     * 递增后 save。</p>
     *
     * <p><b>为什么是错的</b>：{@code FileRecord} 对应的 {@code fe_file_record} 是<b>操作日志表</b>
     * （recordType / recordInfo / logFloor / 操作人 / 操作时间……），
     * 而文件的版本号在<b>文件主表</b> {@code fe_file_manager.version_num}。
     * 两者 id 空间也不一样 ⇒ 用文件 id 去查日志表<b>查不到</b>，
     * 于是这段代码每次都是空转：<b>版本号从来没有 +1 过</b>。
     * 更糟的是万一哪天 id 撞上了，它会去<b>改一条操作日志</b>。</p>
     *
     * <p><b>正确入口</b>：{@code FileManagerRepository.findById} ⇒ {@code FileLibrary}（文件主表实体）
     * 读出当前 {@code version_num}，+1 后用
     * {@code updateVersionNum(fileId, newVersion, operator)} 写回 {@code fe_file_manager}。</p>
     *
     * <p><b>操作人怎么来</b>：DS 的回调是服务器到服务器请求，浏览器登录态不在这条链路上，
     * 所以 {@code update_by} 不能用当前登录人。打开会话时已把编辑者 userId 存进 Redis
     * （见 {@code OnlyOfficeConfigBuilder#buildConfig}），这里按 documentKey 取回；
     * 取不到时退到一个明确的系统标识，而不是写成空。</p>
     *
     * @param fileId      文件ID
     * @param documentKey 文档会话Key（用于反查编辑者；可为空）
     */
    private void updateFileVersion(String fileId, String documentKey) {
        try {
            Long id = Long.parseLong(fileId);
            Optional<FileLibrary> fileOpt = fileManagerRepository.findById(id);
            if (fileOpt.isEmpty()) {
                // 20261026-chenweihua：文件不存在（可能已被删除）时不要静默跳过，
                // 记一条 warn —— 「保存成功但版本号没动」是最难查的一类问题。
                log.warn("文件版本更新跳过: 文件不存在, fileId={}", fileId);
                return;
            }
            FileLibrary fileLibrary = fileOpt.get();
            int currentVersion = fileLibrary.getVersionNum() != null ? fileLibrary.getVersionNum() : 0;
            int newVersion = currentVersion + 1;

            // 操作人：优先取本次会话的发起人；取不到则用系统标识（不写空字符串）
            String operator = onlyOfficeService.getFileEditorUser(documentKey);
            if (StrUtil.isBlank(operator)) {
                operator = SYSTEM_OPERATOR;
            }

            int rows = fileManagerRepository.updateVersionNum(id, newVersion, operator);
            log.info("文件版本更新: fileId={}, oldVersion={}, newVersion={}, operator={}, rows={}",
                    fileId, currentVersion, newVersion, operator, rows);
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
                // 20261026-chenweihua：会话结束，编辑者记录一并清理
                onlyOfficeService.delFileEditorUser(callbackData.getKey());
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

            // 更新文件版本（落到文件主表 fe_file_manager.version_num）
            updateFileVersion(fileId, params.get("key"));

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
