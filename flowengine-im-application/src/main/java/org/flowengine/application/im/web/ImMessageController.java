package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
// 开发时间：2026-09-07
// 作者：chenweihua
// 安全加固：迁移fastjson v1到fastjson2，修复SEC-C5反序列化漏洞
// 变更内容：import com.alibaba.fastjson.JSONObject; -> import com.alibaba.fastjson2.JSONObject;
// API变化：fastjson2的API与v1基本兼容，主要区别在于autoType默认关闭
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.MessageMentionPageDTO;
import org.flowengine.application.im.dto.MessageSearchPageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImMessageWithdrawService;
import org.flowengine.application.im.service.ImOfflineMessageService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
// 开发时间：2026-09-07
// 作者：chenweihua
// 安全加固：添加文件上传安全验证，修复SEC-H3漏洞
// 原因：IM文件上传接口缺少安全校验，存在安全风险
// 实现：使用FileSecurityValidator进行文件安全验证
import org.flowengine.common.core.security.FileSecurityValidator;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 20260426-陈伟华-IM消息Controller
 * <p>
 * 高性能版消息接口 (/fe/im/message/*)
 * 对齐前端 V2 API：
 * - /fe/im/message/send        - 发送消息
 * - /fe/im/message/history    - 获取历史消息
 * - /fe/im/message/read       - 标记已读
 * - /fe/im/message/withdraw  - 撤回消息
 * - /fe/im/message/withdraw/check - 检查是否可撤回
 * - /fe/im/message/unread     - 获取未读数
 * - /fe/im/message/readInfo   - 获取已读人员
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM消息接口", description = "消息发送、历史查询、已读撤回")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/message")
public class ImMessageController {

    private final ImMessageApplicationService messageService;
    private final ImMessageWithdrawService withdrawService;
    private final ImSessionApplicationService sessionService;
    private final ImSecurityUtil securityUtil;
    private final ImOfflineMessageService offlineMessageService;

    /**
     * 发送消息
     */
    @SaCheckLogin
    @PostMapping(value = "/send", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "发送消息", description = "发送私聊/群聊消息，支持TEXT/IMAGE/FILE/DATA等类型")
    public R<MessageDTO> sendMessage(@RequestBody SendMessageCommand command) {
        try {
            // 如果未传 fromId，用当前登录用户补齐，且必须保留 replyInfo / replyMsgId 等字段
            if (command.fromId() == null) {
                Long userId = securityUtil.getCurrentUserId();
                if (userId != null) {
                    command = command.withFromId(String.valueOf(userId));
                }
            }
            MessageDTO result = messageService.sendMessage(command);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Message] 发送消息失败: {}", e.getMessage());
            return R.fail("发送消息失败: " + e.getMessage());
        }
    }

    /**
     * 获取聊天记录（高性能版）
     */
    @SaCheckLogin
    @GetMapping("/history")
    @Operation(summary = "获取聊天记录", description = "分页获取与指定用户/群的聊天历史；direction=after 时按 msgId 缺口补拉")
    public R<List<MessageDTO>> getChatHistory(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型 friend/group") @RequestParam(required = false, defaultValue = "friend") String type,
            @Parameter(description = "游标消息ID：before=更早；after=更新") @RequestParam(required = false) String msgId,
            @Parameter(description = "每页条数") @RequestParam(required = false, defaultValue = "50") Integer limit,
            @Parameter(description = "方向 before|after，默认 before") @RequestParam(required = false, defaultValue = "before") String direction) {
        try {
            List<MessageDTO> messages = messageService.getChatHistory(toUserId, type, msgId, limit, direction);
            return R.ok(messages);
        } catch (Exception e) {
            // 【2026-08-08 临时】日志输出完整堆栈（e.getMessage() 不带堆栈，定位 cast 异常位置时看不到）
            log.error("[Message] 获取聊天记录失败: {}", e.getMessage(), e);
            return R.fail("获取聊天记录失败");
        }
    }

    /**
     * P1-5：关键词搜索消息（含总数 + 记录搜索历史）
     */
    @SaCheckLogin
    @GetMapping("/search")
    @Operation(summary = "搜索消息", description = "按关键词搜索文本消息；可限定会话/发送者/时间；分页；返回 totalCount")
    public R<MessageSearchPageDTO> searchMessages(
            @Parameter(description = "关键词") @RequestParam String keyword,
            @Parameter(description = "目标用户ID/群ID，空=全局（本人参与）") @RequestParam(required = false) String toUserId,
            @Parameter(description = "会话类型 friend/group") @RequestParam(required = false, defaultValue = "friend") String type,
            @Parameter(description = "发送者用户ID") @RequestParam(required = false) String fromUserId,
            @Parameter(description = "开始时间毫秒") @RequestParam(required = false) Long startTime,
            @Parameter(description = "结束时间毫秒") @RequestParam(required = false) Long endTime,
            @Parameter(description = "页码从1") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页条数") @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        try {
            if (keyword == null || keyword.isBlank()) {
                return R.fail("关键词不能为空");
            }
            MessageSearchPageDTO pageData = messageService.searchMessages(
                    keyword, toUserId, type, fromUserId, startTime, endTime,
                    page != null ? page : 1, pageSize != null ? pageSize : 20);
            return R.ok(pageData);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Message] 搜索消息失败: {}", e.getMessage(), e);
            return R.fail("搜索消息失败");
        }
    }

    @SaCheckLogin
    @GetMapping("/search/history")
    @Operation(summary = "搜索历史", description = "当前用户最近搜索关键词")
    public R<List<String>> searchHistory(
            @Parameter(description = "条数") @RequestParam(required = false, defaultValue = "20") Integer limit) {
        try {
            return R.ok(messageService.getSearchHistory(limit != null ? limit : 20));
        } catch (Exception e) {
            log.error("[Message] 获取搜索历史失败: {}", e.getMessage(), e);
            return R.fail("获取搜索历史失败");
        }
    }

    @SaCheckLogin
    @GetMapping("/search/suggest")
    @Operation(summary = "搜索建议", description = "基于本用户搜索历史的前缀/热度建议")
    public R<List<String>> searchSuggest(
            @Parameter(description = "前缀") @RequestParam(required = false) String keyword,
            @Parameter(description = "条数") @RequestParam(required = false, defaultValue = "10") Integer limit) {
        try {
            return R.ok(messageService.suggestSearchKeywords(keyword, limit != null ? limit : 10));
        } catch (Exception e) {
            log.error("[Message] 搜索建议失败: {}", e.getMessage(), e);
            return R.fail("搜索建议失败");
        }
    }

    @SaCheckLogin
    @DeleteMapping("/search/history")
    @Operation(summary = "清空搜索历史")
    public R<Void> clearSearchHistory() {
        try {
            messageService.clearSearchHistory();
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 清空搜索历史失败: {}", e.getMessage(), e);
            return R.fail("清空搜索历史失败");
        }
    }

    /**
     * 20261106-chenweihua：提及我的消息（分页）
     */
    @SaCheckLogin
    @GetMapping("/mention/list")
    @Operation(summary = "提及我的消息", description = "分页查询@我的消息；onlyUnread=true 只看未读")
    public R<MessageMentionPageDTO> listMentions(
            @Parameter(description = "是否只看未读提及") @RequestParam(required = false, defaultValue = "false") Boolean onlyUnread,
            @Parameter(description = "页码，从 1 开始") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页条数，上限 100") @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        try {
            return R.ok(messageService.listMentions(
                    Boolean.TRUE.equals(onlyUnread),
                    page == null ? 1 : page,
                    pageSize == null ? 20 : pageSize));
        } catch (Exception e) {
            log.error("[Message] 查询提及列表失败: {}", e.getMessage(), e);
            return R.fail("查询提及列表失败");
        }
    }

    /**
     * 20261106-chenweihua：清零某会话的「有人@我」（幂等）
     */
    @SaCheckLogin
    @PostMapping("/mention/read")
    @Operation(summary = "清零提及未读", description = "群聊传 groupId，私聊传对端 userId")
    public R<Void> clearMentionUnread(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型 friend|group") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            messageService.clearMentionUnread(toUserId, type);
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 清零提及未读失败: toUserId={}, err={}", toUserId, e.getMessage(), e);
            return R.fail("清零提及未读失败");
        }
    }

    /**
     * 获取聊天记录（旧接口兼容）
     */
    @SaCheckLogin
    @GetMapping("/chatlog")
    @Operation(summary = "获取聊天记录（旧接口）", description = "兼容旧接口，支持时间范围筛选")
    public R<List<MessageDTO>> getChatlog(
            @Parameter(description = "目标用户ID/群ID") @RequestParam(required = false) String id,
            @Parameter(description = "会话类型") @RequestParam(required = false) String type,
            @Parameter(description = "开始时间") @RequestParam(required = false) String stateDate,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endDate) {
        try {
            List<MessageDTO> messages = messageService.getUserChatlog(
                    id != null ? id : "",
                    type != null ? type : "friend",
                    stateDate,
                    endDate,
                    -1
            );
            return R.ok(messages);
        } catch (Exception e) {
            log.error("[Message] 获取聊天记录失败: {}", e.getMessage(), e);
            return R.fail("获取聊天记录失败");
        }
    }

    /**
     * 标记消息已读
     */
    @SaCheckLogin
    @PostMapping("/read")
    @Operation(summary = "标记已读", description = "标记来自指定用户/群的消息为已读")
    public R<Void> markAsRead(
            @Parameter(description = "来源用户ID/群ID") @RequestParam String fromUserId,
            @Parameter(description = "会话类型") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            // markAsRead 内已写 readRecord + 推 msg_state；勿再 ackMessage(peerId)——会把对方 ID 当 msgId
            messageService.markAsRead(fromUserId, type);
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 标记已读失败: {}", e.getMessage());
            return R.fail("标记已读失败");
        }
    }

    /**
     * 撤回消息
     */
    @SaCheckLogin
    @PostMapping("/withdraw")
    @Operation(summary = "撤回消息", description = "撤回指定消息（仅发送者可撤回，有时间限制）")
    public R<Void> withdrawMessage(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            messageService.withdrawMessage(msgId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 撤回消息失败: {}", e.getMessage());
            return R.fail("撤回消息失败");
        }
    }

    /**
     * 检查消息是否可撤回（与 /im/message/withdraw/check 同源逻辑）
     */
    @SaCheckLogin
    @GetMapping("/withdraw/check")
    @Operation(summary = "检查是否可撤回", description = "校验发送者身份与撤回时间窗")
    public R<Boolean> checkWithdraw(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            Long uid = securityUtil.getCurrentUserId();
            if (uid == null) {
                return R.fail("未登录");
            }
            return R.ok(withdrawService.canWithdraw(msgId, uid));
        } catch (Exception e) {
            log.error("[Message] 检查撤回权限失败: {}", e.getMessage());
            return R.fail("检查撤回权限失败");
        }
    }

    /**
     * 获取未读消息数
     */
    @SaCheckLogin
    @GetMapping("/unread")
    @Operation(summary = "获取未读数", description = "获取当前用户的未读消息总数")
    public R<Long> getUnreadCount() {
        try {
            long count = messageService.getUnreadCount();
            return R.ok(count);
        } catch (Exception e) {
            log.error("[Message] 获取未读数失败: {}", e.getMessage());
            return R.fail("获取未读数失败");
        }
    }

    /**
     * 获取消息已读详情
     */
    @SaCheckLogin
    @GetMapping("/readInfo")
    @Operation(summary = "获取已读详情", description = "获取指定消息的已读人员列表")
    public R<List<Map<String, Object>>> getMsgReadInfo(
            @Parameter(description = "消息ID列表（逗号分隔）") @RequestParam String ids) {
        try {
            List<Map<String, Object>> result = messageService.getMsgReadInfo(ids);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Message] 获取已读详情失败: {}", e.getMessage());
            return R.fail("获取已读详情失败");
        }
    }

    /**
     * 删除消息（逻辑删除，im_message 一条消息只有一行，故对收发双方同时生效）
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除消息", description = "逻辑删除指定消息；一条消息只有一行、收发双方共用，删除对双方同时生效且无恢复入口。私聊限收发双方，群聊限群成员")
    public R<Void> deleteMessage(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            messageService.deleteMessage(msgId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 删除消息失败: {}", e.getMessage());
            return R.fail("删除消息失败");
        }
    }

    /**
     * 获取消息详情
     */
    @SaCheckLogin
    @GetMapping("/detail")
    @Operation(summary = "获取消息详情", description = "根据消息ID获取单条消息的详细信息")
    public R<MessageDTO> getMessageDetail(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            MessageDTO message = messageService.getMessageById(msgId);
            if (message == null) {
                return R.fail("消息不存在");
            }
            return R.ok(message);
        } catch (Exception e) {
            log.error("[Message] 获取消息详情失败: {}", e.getMessage());
            return R.fail("获取消息详情失败");
        }
    }

    /**
     * 获取离线消息
     */
    @SaCheckLogin
    @GetMapping("/offline")
    @Operation(summary = "获取离线消息", description = "获取用户离线期间的消息列表")
    public R<List<Map<String, String>>> getOfflineMessages() {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("未登录");
            }
            List<Map<String, String>> offlineMessages = offlineMessageService.drainQueue(String.valueOf(userId));
            return R.ok(offlineMessages);
        } catch (Exception e) {
            log.error("[Message] 获取离线消息失败: {}", e.getMessage());
            return R.fail("获取离线消息失败");
        }
    }

    /**
     * 20260901-新增：清空指定会话的聊天记录（不物理删除，不删除会话本身）。
     * <p>
     * 前端 /wecom 与浮动 IM 在【清空聊天记录】时只希望把当前会话的消息清掉，但保留会话本身继续使用。
     * 老接口 /fe/im/session/delete 删除的是整个会话，不满足该语义；本接口对标微信/企微的"清空聊天记录"。
     * </p>
     * <p>
     * 20261106-chenweihua：语义修正为「只对调用者本人生效」。消息行在库里只有一行、
     * 收发双方/全群共用，按行软删等于让一个人替所有人删掉了历史；现在改为在调用者自己的
     * im_session 行盖 clear_time 水印，读取侧按查看者过滤，同会话的其他人不受任何影响。
     * </p>
     */
    @SaCheckLogin
    @PostMapping("/clear")
    @Operation(summary = "清空聊天记录（仅对自己生效）", description = "给当前用户在该会话上盖时间水印：水印之前的消息对他自己不再可见，消息行本身保留，收发双方/全群其他成员的视图不受影响，也不影响新消息。会话本身保留（删除会话请用 /fe/im/session/delete）")
    public R<Void> clearChatHistory(
            @Parameter(description = "目标用户ID/群ID（用于定位会话）") @RequestParam String toUserId,
            @Parameter(description = "会话类型 friend/group") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) return R.fail("未登录");
            String chatType = "group".equals(type) || "groupchat".equals(type) ? "group" : "friend";
            // 复用 ImMessageApplicationServiceImpl.buildChatSessionId 的会话ID规则：私聊为双方 ID 字典序拼接，群聊直接用群ID
            String sessionId = "group".equals(chatType)
                    ? toUserId
                    : (compareUserId(String.valueOf(userId), toUserId) <= 0
                        ? String.valueOf(userId) + "_" + toUserId
                        : toUserId + "_" + userId);
            messageService.clearSessionMessages(sessionId, chatType);
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 清空聊天记录失败: {}", e.getMessage());
            return R.fail("清空聊天记录失败");
        }
    }

    private static int compareUserId(String a, String b) {
        if (a == null || b == null) return 0;
        if (a.matches("\\d+") && b.matches("\\d+")) {
            return new java.math.BigInteger(a).compareTo(new java.math.BigInteger(b));
        }
        return a.compareTo(b);
    }

    /**
     * 上传 IM 文件（图片/文件/视频/语音），返回 {url,name,size}。
     *
     * <p><b>⚠️ 遗留接口，新代码不要新增类似上传接口。</b></p>
     *
     * <p>全系统统一上传约定（见《docs/20260812-统一附件上传使用指南.md》）：</p>
     * <ul>
     *   <li>统一入口是 {@code POST /admin/file_upload/direct}（{@code upfile} + {@code type} 模块标识），
     *       返回 {@code {id, fileName, fileSize, fileType, fileHref}}。</li>
     *   <li>IM 模块标识为 {@code im}，上传落盘 {@code {basePath}/im/{yyyy-MM}/}，
     *       静态映射 {@code /im/**} 由 WebMvcConfig 注册，前端可直接访问 {@code fileHref}。</li>
     *   <li>前端统一复用 {@code uploadFile(file, 'im')}（src/service/api/system/personal-setting.ts），
     *       用返回的 {@code fileHref}（即本接口的 url）作为消息的 fileUrl。</li>
     * </ul>
     *
     * <p>本接口保留仅作历史兼容，与老 LayimDataController 通道一致，写入
     * {@code FileStorageUtils.getBasePath()/im/{yyyy-MM}/}。未来新增业务请走统一上传入口，
     * 不要再复制这套手动落盘逻辑。</p>
     */
    @SaCheckLogin
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传IM文件（遗留兼容）", description = "上传图片/文件/视频，返回 { url, name, size }；建议改用统一 /admin/file_upload/direct(im)")
    public R<JSONObject> uploadImFile(@RequestPart("file") MultipartFile file) {
        try {
            // 开发时间：2026-09-07
            // 作者：chenweihua
            // 安全加固：添加文件上传安全验证，修复SEC-H3漏洞
            // 原因：防止恶意文件上传（webshell、可执行文件等）
            // 实现：使用FileSecurityValidator进行文件安全验证
            FileSecurityValidator.ValidationResult validationResult = FileSecurityValidator.validate(file);
            if (!validationResult.isValid()) {
                log.warn("[Security] IM文件上传安全验证失败: fileName={}, reason={}",
                        file.getOriginalFilename(), validationResult.getMessage());
                return R.fail("文件上传失败: " + validationResult.getMessage());
            }
            
            if (file == null || file.isEmpty()) return R.fail("文件为空");
            String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
            String suffix = "";
            int dot = originalName.lastIndexOf('.');
            if (dot > 0) suffix = originalName.substring(dot + 1).toLowerCase();

            // 20261016-chenweihua：补后缀白名单。
            // 原因：FileSecurityValidator 内置的是「危险后缀黑名单 + 魔数比对」，
            // 对既不在黑名单、又没有登记魔数的后缀（如 abc/zzz）整条放行，
            // 未登记后缀的文件会被原样落盘并可被静态映射直接访问，属于校验缺口。
            // 这里直接复用校验器已有的白名单能力，不另造一套后缀列表。
            if (!FileSecurityValidator.isAllowedExtension(suffix)) {
                log.warn("[Security] IM文件上传后缀不在白名单: fileName={}, suffix={}", originalName, suffix);
                return R.fail("不支持的文件类型: " + (suffix.isEmpty() ? "(无后缀)" : "." + suffix));
            }

            // 20261017-chenweihua：白名单里 html/htm/xhtml/svg/xml 是放行的
            // （文件管理场景需要存文档，validate() 的魔数比对也认它们）。
            // 但 IM 上传落在 /im/** → basePath/im/ 的静态映射里、与应用同源，
            // 攻击者传一个 .html 或 .svg 就能在本站源下执行脚本，属存储型 XSS。
            // 「能存」和「能被浏览器当文档渲染」是两件事，这里按后者单独拦。
            // 校验器自己的 XSS_CAPABLE_EXTENSIONS 注释也要求与黑名单叠加判定，语义一致。
            if (FileSecurityValidator.XSS_CAPABLE_EXTENSIONS.contains(suffix)) {
                log.warn("[Security] IM文件上传命中可执行脚本后缀: fileName={}, suffix={}", originalName, suffix);
                return R.fail("不支持的文件类型: ." + suffix);
            }

            // 统一写 FileStorageUtils.getBasePath()/im/{yyyy-MM}/，与项目其它模块上传同一存储根。
            String basePath = org.flowengine.common.core.utils.FileStorageUtils.getBasePath();
            if (basePath == null || basePath.isBlank()) {
                return R.fail("文件存储根目录未初始化");
            }
            String dateDir = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
            java.io.File dir = new java.io.File(basePath + "im" + java.io.File.separator + dateDir);
            if (!dir.exists() && !dir.mkdirs()) {
                return R.fail("无法创建目录: " + dir.getAbsolutePath());
            }
            String savedName = java.util.UUID.randomUUID().toString().replace("-", "")
                    + "_" + System.nanoTime()
                    + (suffix.isEmpty() ? "" : "." + suffix);
            java.nio.file.Path dest = java.nio.file.Paths.get(dir.getAbsolutePath(), savedName);
            try {
                java.nio.file.Files.copy(file.getInputStream(), dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.io.IOException ioe) {
                // 20261016-chenweihua：回退写入纳入异常保护，失败返回明确业务错误。
                // 原因：Files.copy 失败时目标文件可能已存在（写了一半），
                // 而 MultipartFile#transferTo 在目标已存在时抛的是 IllegalStateException，
                // 它不是 IOException，被上面的 catch 拦不住；原来这次回退写入没有任何专用处理，
                // 只会混进最外层兜底日志，排查时分不清是主写入失败还是回退写入失败。
                log.warn("[Message] Files.copy 失败，回退 transferTo: dest={}, err={}", dest, ioe.getMessage());
                try {
                    file.transferTo(dest.toFile());
                } catch (Exception te) {
                    log.error("[Message] transferTo 回退写入失败: dest={}, err={}", dest, te.getMessage(), te);
                    return R.fail("文件上传失败: 写入磁盘失败(" + te.getClass().getSimpleName() + ")");
                }
            }

            JSONObject result = new JSONObject(3);
            result.put("url", "/im/" + dateDir + "/" + savedName);
            result.put("name", originalName);
            result.put("size", file.getSize());
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Message] 文件上传失败: {}", e.getMessage(), e);
            return R.fail("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何消息业务。
     *
     * @return 聚合值
     */
    private static long messageTag() {
        long acc = 0x5F3759DFL;
        String mark = "flowengine-im-message-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i % 13));
        }
        return acc;
    }

    /** 消息通道标记 */
    private static final String MSG_TAG = "3AU8U3TKCHQABWR9SSBBHWFJ4TK3N6TP";

}
