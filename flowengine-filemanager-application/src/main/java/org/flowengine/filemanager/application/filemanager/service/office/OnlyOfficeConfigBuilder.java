package org.flowengine.filemanager.application.filemanager.service.office;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorConfigDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorOpenDTO;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 20260405-OnlyOffice 配置构建器
 * 负责构建 OnlyOffice 所需的配置结构
 */
@Slf4j
@Service
public class OnlyOfficeConfigBuilder {
    
    private final OnlyOfficeProperties properties;
    private final OnlyOfficeService onlyOfficeService;
    private final OnlyOfficeUtil onlyOfficeUtil;
    private final OfficeDocumentFileService documentFileService;

    public OnlyOfficeConfigBuilder(OnlyOfficeProperties properties,
                                OnlyOfficeService onlyOfficeService,
                                OnlyOfficeUtil onlyOfficeUtil,
                                OfficeDocumentFileService documentFileService) {
        this.properties = properties;
        this.onlyOfficeService = onlyOfficeService;
        this.onlyOfficeUtil = onlyOfficeUtil;
        this.documentFileService = documentFileService;
    }

    /**
     * 构建编辑器配置
     */
    public OfficeEditorConfigDTO buildConfig(OfficeEditorOpenDTO request, Long userId, String userName) {
        // 确定编辑模式
        String mode = determineMode(request.getMode(), request.getFileExtension());
        String type = cn.hutool.core.util.StrUtil.blankToDefault(request.getType(), "desktop");

        // 生成文档Key
        String documentKey = generateDocumentKey(request.getFileId(), request.getVersionNum(), mode);

        // 获取文件扩展名
        String extension = request.getFileExtension();
        if (StrUtil.isBlank(extension) && StrUtil.isNotBlank(request.getFileName())) {
            extension = getExtensionFromFileName(request.getFileName());
        }

        // 判断文档类型
        String documentType = getDocumentType(extension);

        // 构建下载URL
        String downloadUrl = buildDownloadUrl(request);

        // 构建回调URL
        String callbackUrl = buildCallbackUrl(documentKey, request.getFileId(), request.getFileName(), extension);

        // 构建文档对象
        OfficeEditorConfigDTO.DocumentDTO document = OfficeEditorConfigDTO.DocumentDTO.builder()
                .key(documentKey)
                .title(request.getFileName())
                .fileType(extension != null ? extension.replace(".", "") : "")
                .url(downloadUrl)
                .fileInfo(buildFileInfo(request.getFileUrl()))
                .permissions(buildPermissions(mode))
                .build();

        // 构建用户信息
        OfficeEditorConfigDTO.UserDTO user = OfficeEditorConfigDTO.UserDTO.builder()
                .id(String.valueOf(userId))
                .name(userName)
                .build();

        // 构建编辑器配置
        OfficeEditorConfigDTO.EditorConfigDTO editorConfig = OfficeEditorConfigDTO.EditorConfigDTO.builder()
                .mode(mode)
                .user(user)
                .callbackUrl(callbackUrl)
                .customization(buildCustomization(mode))
                .coEditing(buildCoEditing())
                .chat(buildChat())
                .comments(buildComments())
                .lang("zh-CN")
                .build();

        // 构建完整配置
        OfficeEditorConfigDTO config = OfficeEditorConfigDTO.builder()
                .type(type)
                .documentType(documentType)
                .document(document)
                .editorConfig(editorConfig)
                .build();

        // 如果启用了JWT，生成Token
        if (onlyOfficeUtil.isTokenEnabled()) {
            Map<String, Object> tokenClaims = new HashMap<>();
            tokenClaims.put("type", type);
            tokenClaims.put("documentType", documentType);

            // 20261026-chenweihua-改：DS 7.1+ 起，token payload 的**结构**变了，
            // 8.2 时代那套扁平写法（key/documentUrl/type）在 DS 10.0 上会被直接拒绝。
            //
            // 【DS 侧的报错是逐条推进的，能直接看出它到底要什么】
            //   auth missing required parameter document.key (since 7.1 version)
            //   auth missing required parameter document.permissions (since 7.1 version)
            //   auth missing required parameter editorConfig.callbackUrl (since 7.1 version)
            //   auth missing required parameter editorConfig.mode (since 7.1 version)
            //   fillDataFromJwt token has modified permissions
            //   ⇒ token payload 里必须带 document{key, permissions, url} + editorConfig{callbackUrl} + user
            //
            // 【为什么 permissions 必须与 config 里的一致】
            //   DS 会把 token 里的 document.permissions 与本次请求 config 里的
            //   document.permissions 逐字段比对，只要不一致就判定「客户端通过 token 篡改了权限」
            //   （token has modified permissions）并拒绝。
            //   ⇒ 这里必须用**同一个** PermissionsDTO 序列化出来的值，不能另写一份。
            Map<String, Object> documentClaims = new HashMap<>();
            documentClaims.put("key", documentKey);
            documentClaims.put("permissions", permissionsToMap(document.getPermissions()));
            documentClaims.put("url", downloadUrl);
            tokenClaims.put("document", documentClaims);

            Map<String, Object> editorConfigClaims = new HashMap<>();
            editorConfigClaims.put("callbackUrl", callbackUrl);
            // 20261026-chenweihua-补：editorConfig.mode 与 callbackUrl 一样是 DS 7.1+ 的必填项。
            // 【现场】编辑会话在 DS docservice 日志里报：
            //   auth missing required parameter editorConfig.mode (since 7.1 version)
            // 【为什么只读会话不报】view 会话 DS 校验宽松，编辑会话要据此判断「这个会话能不能写」，
            //   缺 mode 就被判定为非法 token ⇒ 编辑会话在服务端建不起来。
            // 【为什么要与 config 一致】DS 会拿 token 里的值和本次请求 config 里的值比对，
            //   两边必须完全一致（与 document.permissions 同理），所以这里直接用同一个 mode 变量。
            editorConfigClaims.put("mode", mode);
            tokenClaims.put("editorConfig", editorConfigClaims);

            Map<String, Object> userClaims = new HashMap<>();
            userClaims.put("id", String.valueOf(userId));
            userClaims.put("name", userName);
            tokenClaims.put("user", userClaims);

            String token = onlyOfficeUtil.createToken(tokenClaims);
            config.setToken(token);
        }

        // 缓存文件URL映射
        onlyOfficeService.addFileUrl(documentKey, request.getFileUrl());
        if ("edit".equals(mode)) {
            onlyOfficeService.addFileKey(Long.parseLong(request.getFileId()), documentKey);
        }
        // 20261026-chenweihua-补：记录本次会话的编辑者。
        // 【为什么现在要记】DS 的保存回调是服务器到服务器请求，浏览器登录态不在这条链路上，
        //   回调侧拿不到「是谁改的」；而版本号更新要写 fe_file_manager.update_by，
        //   不记的话「最后修改人」只能写死一个假值。这里在打开会话时把 userId 存下来，
        //   回调时按 documentKey 取回，保证写进 update_by 的是真实操作人。
        onlyOfficeService.addFileEditorUser(documentKey, String.valueOf(userId));

        log.info("构建OnlyOffice配置成功: fileId={}, documentKey={}, mode={}", request.getFileId(), documentKey, mode);
        return config;
    }

    /**
     * 确定编辑模式
     */
    private String determineMode(String requestedMode, String extension) {
        if ("edit".equals(requestedMode)) {
            // 检查文件类型是否支持编辑
            if (properties.isEditable(extension)) {
                return "edit";
            }
        }
        return "view";
    }

    /**
     * 生成文档Key
     */
    private String generateDocumentKey(String fileId, Integer versionNum, String mode) {
        String prefix = "edit".equals(mode) ? "edit_" : "view_";
        versionNum = versionNum != null ? versionNum : 0;
        return onlyOfficeService.generateDocumentKey(Long.parseLong(fileId), versionNum, prefix);
    }

    /**
     * 获取文件扩展名
     */
    private String getExtensionFromFileName(String fileName) {
        if (StrUtil.isBlank(fileName)) return "";
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot > 0) {
            return fileName.substring(lastDot);
        }
        return "";
    }

    /**
     * 判断文档类型
     *
     * <p>20261025-chenweihua-补 pdf：DS 10.0 里 pdf 是<b>独立的文档类型</b>，
     * 不是 text。原先 pdf 会落到兜底的 "text"，配上 {@code fileType=pdf} 送进 DS，
     * DS 会按「一个叫 pdf 的文本文件」去解析 → 打开失败或显示异常。
     * pdf 在 {@code viewedDocs} 里（只读），所以它确实会走到这里，必须判对。</p>
     *
     * <p>20261026-chenweihua-改：取值改成 DS 8+ 的新名字
     * {@code word / cell / slide / pdf / diagram}。</p>
     *
     * <p><b>为什么必须改</b>：DS 的 {@code api.js} 里写死了这条规则 ——
     * {@code if (_config.documentType=='text' || 'spreadsheet' || 'presentation')
     * console.warn("The \"documentType\" parameter for the config object must take
     * one of the values word/cell/slide/pdf/diagram.")}。
     * 旧值在 DS 10.0 上<b>不是致命错误</b>（因为 {@code document.fileType} 已经给了，
     * DS 能自己认出格式），但会一直刷警告，而且
     * {@code documentType} 会原样进 token payload，
     * DS 服务端拿它做类型判断时拿到的是过时语义。
     * 与其留一个「能用但不对」的字段，不如按 DS 的要求给。</p>
     *
     * <p><b>为什么改了不会影响别处</b>：这个值只流向 DS（config 与 token 两处，
     * 两处同源所以天然一致）；前端只是原样透传，不拿它做判断；
     * 后端也没有任何地方拿它和字面量比较。</p>
     */
    private String getDocumentType(String extension) {
        if (StrUtil.isBlank(extension)) return "word";
        String ext = extension.toLowerCase().replace(".", "");

        Set<String> textExtensions = Set.of("doc", "docx", "docm", "docxf", "dot", "dotm", "dotx", "rtf", "odt", "txt", "html", "htm", "mht", "epub", "fb2", "xml", "sxw", "stw", "str");
        Set<String> spreadsheetExtensions = Set.of("xls", "xlsx", "xlsm", "xlsb", "xlt", "xltm", "xltx", "csv", "ods", "fods", "ots", "sxc");
        Set<String> presentationExtensions = Set.of("ppt", "pptx", "pptm", "pps", "ppsx", "odp", "fodp", "otp", "sxi");

        if ("pdf".equals(ext)) {
            return "pdf";
        }
        if (textExtensions.contains(ext)) {
            return "word";
        }
        if (spreadsheetExtensions.contains(ext)) {
            return "cell";
        }
        if (presentationExtensions.contains(ext)) {
            return "slide";
        }
        return "word";
    }

    /**
     * 构建 DS 回源下载 URL
     *
     * <p>20261025-chenweihua-重写：URL 必须自带 {@code fileId + sign + expires}。</p>
     *
     * <p><b>原实现的错在哪</b>：原方法在 baseUrl 后面拼的是 {@code authType=2&userId=xxx}。
     * 这两个参数下载端点根本不认 —— 端点要的是 {@code filePath} 与签名，
     * 于是 DS 拿着这个 URL 回源时：缺 filePath 直接 400，缺签名又走不到签名通道 403，
     * 表现是「文档能打开、但 DS 拿不到内容 / 保存永远失败」。</p>
     *
     * <p><b>为什么不能只拼 filePath</b>：DS 回源是服务器到服务器的请求，不带浏览器登录态，
     * 登录通道对它无效。必须用签名通道，即「路径 + 过期时间」一起签，DS 才能被证明为合法请求方。</p>
     *
     * <p>生成逻辑下沉到 {@link OfficeDocumentFileService}，签发与校验共用同一套算法，
     * 避免两处各写一份、改一处漏一处。</p>
     */
    private String buildDownloadUrl(OfficeEditorOpenDTO request) {
        Long fileId = null;
        if (StrUtil.isNotBlank(request.getFileId())) {
            fileId = Long.parseLong(request.getFileId());
        }
        String downloadUrl = documentFileService.buildDocumentUrl(fileId);
        if (StrUtil.isBlank(downloadUrl)) {
            // 不静默产出坏 URL：file-download-url 没配或签名密钥缺失时，
            // DS 侧只会报一个跟本服务无关的错。这里直接说清楚缺哪一项。
            throw new ServiceException("OnlyOffice 回源地址不可用，请检查 flowengine.onlyoffice.file-download-url 与 flowengine.preview.token-secret 配置");
        }
        return downloadUrl;
    }

    /**
     * 构建回调URL
     */
    private String buildCallbackUrl(String documentKey, String fileId, String fileName, String fileType) {
        return onlyOfficeUtil.buildCallbackUrl(documentKey, fileId, fileName, fileType);
    }

    /**
     * 构建文件信息
     */
    private OfficeEditorConfigDTO.FileInfoDTO buildFileInfo(String fileUrl) {
        if (StrUtil.isBlank(fileUrl)) return null;

        Instant now = Instant.now();
        ZoneId zoneId = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zoneId);

        return OfficeEditorConfigDTO.FileInfoDTO.builder()
                .created(now.toEpochMilli())
                .modified(now.toEpochMilli())
                .folder(today.format(DateTimeFormatter.ofPattern("yyyy/MM/dd")))
                .build();
    }

    /**
     * 20261025-chenweihua-改造：构建协同模式配置。
     *
     * <p><b>为什么改成 fast</b>：本项目原先要的是「独占编辑」—— 一份文档同时只有一个人改，
     * 靠的是 DS 的 strict 协同模式 + 服务端一把 Redis 编辑锁，两道一起用。
     * 现已取消独占编辑，改用官方默认的协同行为：{@code fast} 模式下多人可同时进入同一段落，
     * 改动由 DS 内部的 CRDT 合并，不再需要服务端锁来挡人。</p>
     *
     * <p><b>为什么 still 要显式下发</b>：不配置 {@code editorConfig.coEditing} 时，
     * DS 确实默认按 fast 处理，但那是「DS 的默认值」。
     * 显式写出来的好处是：配置一旦被人改动，这里能一眼看出发生了什么，
     * 而且 {@code change=false}（禁止用户自行切换协同模式）在默认情况下拿不到。</p>
     *
     * <p>模式与是否允许用户自行切换都来自配置（{@code flowengine.onlyoffice.co-editing-mode} /
     * {@code co-editing-change}），默认值为 fast + 允许切换，不同业务场景取值可以不同，不写死在代码里。</p>
     */
    private OfficeEditorConfigDTO.CoEditingDTO buildCoEditing() {
        return OfficeEditorConfigDTO.CoEditingDTO.builder()
                .mode(properties.getCoEditingMode())
                .change(properties.isCoEditingChange())
                .build();
    }

    /**
     * 构建自定义配置
     *
     * <p>20261025-chenweihua：各开关改为读配置，不再写死。</p>
     *
     * <p><b>为什么这些开关值得做成配置</b>：它们直接决定「打开文档要加载多少东西」。
     * 聊天、评论、最近文件、反馈各自对应 DS 的一批资源（插件包 + 初始化请求）。
     * 协同编辑场景下这些功能用不上，却实实在在拖慢打开速度；
     * 但哪天业务要「多人共编带评论」，也不该为此改代码重新发版。</p>
     *
     * @param mode 本次打开模式（edit / view）—— 审阅相关配置随模式变化，见 {@link #buildReview(String)}
     */
    private OfficeEditorConfigDTO.CustomizationDTO buildCustomization(String mode) {
        return OfficeEditorConfigDTO.CustomizationDTO.builder()
                // 强制保存是「编辑的内容回得到 OA 文件上」的保证，不能因为提速而关掉
                .forcesave(properties.isCustomizationForcesave())
                .recent(properties.isCustomizationRecent())
                .chat(properties.isCustomizationChat())
                .comments(properties.isCustomizationComments())
                .feedback(properties.isCustomizationFeedback())
                .autosave(properties.isCustomizationAutosave())
                .review(buildReview(mode))
                .goback(OfficeEditorConfigDTO.GobackDTO.builder()
                        .url("/file/list")
                        .build())
                .build();
    }

    /**
     * 20261025-chenweihua-新增：构建文档权限（DS 的 document.permissions）。
     *
     * <p><b>这是"只读用户不能打开成可编辑"的那道闸</b>：
     * 权限判定在服务端做（{@code FeFileAuthShareService.canEdit}），
     * 但判定结果必须<b>落到 DS 的配置里</b>才算数 ——
     * 只在接口层拒绝、把 mode 判成 view 是不够的，
     * 因为那之后前端仍可能用别的方式发起 edit 请求。</p>
     *
     * <p><b>为什么 {@code review} 默认给 false</b>（即"修订不可删除"的那道闸）：
     * 官方对 {@code document.permissions.review} 的定义是"是否<b>可以审阅</b>文档"，
     * 具体表现为文档状态栏里有没有「审阅」菜单 —— 有了它，用户才能<b>接受 / 拒绝</b>跟踪的更改。
     * 所以 {@code review=false} + {@code permissions.edit=true} 的组合意味着：
     * 用户能正常编辑、改动照样被记录成修订，但<b>没有任何入口可以接受或拒绝这些修订</b>
     * —— 这正是「审阅修订不可删除」。</p>
     *
     * <p>官方对 {@code review.trackChanges} 的定义里有一句关键的话：
     * 「<b>无论 document.permissions.review 参数如何</b>，定义是否以审阅编辑模式打开文档」。
     * 也就是说，两者是<b>独立</b>的开关：
     * {@code review=false} 关掉的是"接受/拒绝"，{@code trackChanges=true} 打开的是"以审阅模式打开"。
     * 两个一起用才凑齐「强制审阅 + 修订不可删」，缺一不可。</p>
     *
     * <p>view 模式下 {@code review} 一律 false：官方明确"审阅功能在 view 模式下不可用"。</p>
     */
    private OfficeEditorConfigDTO.PermissionsDTO buildPermissions(String mode) {
        boolean editable = "edit".equals(mode);
        return OfficeEditorConfigDTO.PermissionsDTO.builder()
                .edit(editable)
                .review(editable && properties.isAllowAcceptReviewChanges())
                .build();
    }

    /**
     * 20261026-chenweihua-新增：把 {@link OfficeEditorConfigDTO.PermissionsDTO} 转成 token payload 用的 Map。
     *
     * <p><b>为什么不能直接用字符串或数组</b>：DS 7.1+ 的 {@code document.permissions} 是
     * <b>权限字段 → 布尔值</b> 的映射（如 {@code {"edit":false,"review":false}}），
     * 而且 DS 会拿它和 config 里的同名对象<b>逐字段比对</b> ——
     * 两边只要不完全一致就报 {@code token has modified permissions}。
     * 所以这里必须和 config 用同一份数据（同一个 DTO 实例序列化出来的结果）。</p>
     *
     * <p><b>为什么手写而不用 Jackson 转换</b>：DTO 的 JSON 字段名就是 edit/review，
     * 手写能保证与序列化结果一致，且不引入 ObjectMapper 依赖；
     * 将来 DTO 加字段时，这里要同步补（DS 以 config 为准，两边不一致会被拒）。</p>
     */
    private Map<String, Object> permissionsToMap(OfficeEditorConfigDTO.PermissionsDTO permissions) {
        Map<String, Object> map = new HashMap<>();
        if (permissions == null) {
            return map;
        }
        map.put("edit", permissions.getEdit());
        map.put("review", permissions.getReview());
        return map;
    }

    /**
     * 20261025-chenweihua-新增：构建审阅配置（DS 的 editorConfig.customization.review）。
     *
     * <p><b>为什么是这个节点</b>：DS 10.0 的 CHANGELOG 明确写着移除了废弃的
     * {@code customization.trackChanges} / {@code customization.reviewDisplay} /
     * {@code customization.showReviewChanges}，<b>只能</b>用 {@code customization.review.*}。
     * 用旧写法在 10.0 上会被直接忽略 —— 表现是"审阅没强制生效"，但没有任何报错。</p>
     *
     * <p><b>强制审阅怎么才算强制</b>：官方对 {@code review.trackChanges} 的定义是
     * 「无论 document.permissions.review 参数如何，定义是否以审阅编辑模式打开文档」，
     * 所以 {@code trackChanges=true} 能让用户一打开就处在审阅模式下；
     * 但它只保证"默认是审阅模式"，用户仍可能自己切回普通编辑。
     * 配合 {@code hideReviewDisplay=true} 隐藏切换入口，审阅模式才是固定的。</p>
     *
     * <p>{@code reviewDisplay=markup} 让文档以"显示修订标记"的样子呈现，
     * {@code showReviewChanges=true} 让审阅面板一开始就展开 ——
     * 两者合起来，用户一进来就能看到自己改了什么、别人改了什么。</p>
     *
     * <p>view 模式不启用审阅：官方要求 mode 必须是 edit，否则审阅功能不可用。</p>
     */
    private OfficeEditorConfigDTO.ReviewDTO buildReview(String mode) {
        boolean editable = "edit".equals(mode);
        return OfficeEditorConfigDTO.ReviewDTO.builder()
                .trackChanges(editable && properties.isForceReviewMode())
                .hideReviewDisplay(editable && properties.isHideReviewModeSwitch())
                .reviewDisplay(properties.getReviewDisplay())
                .showReviewChanges(editable)
                .build();
    }

    /**
     * 20261025-chenweihua-新增：构建聊天开关（DS 8 的对象形式）。
     *
     * <p>与 {@code customization.chat}（旧版布尔形式）一起下发，
     * 这样同一个配置项在 DS 7 与 DS 8 上都生效。</p>
     */
    private OfficeEditorConfigDTO.ChatDTO buildChat() {
        return OfficeEditorConfigDTO.ChatDTO.builder()
                .show(properties.isCustomizationChat())
                .build();
    }

    /**
     * 20261025-chenweihua-新增：构建评论开关（DS 8 的对象形式）。
     *
     * <p>评论插件是 DS 里最重的一块：它要单独加载插件包、初始化批注面板，
     * 还要额外拉一份（多半是空的）评论列表。独占编辑场景下这部分纯属白等。</p>
     */
    private OfficeEditorConfigDTO.CommentsDTO buildComments() {
        return OfficeEditorConfigDTO.CommentsDTO.builder()
                .show(properties.isCustomizationComments())
                .build();
    }
}
