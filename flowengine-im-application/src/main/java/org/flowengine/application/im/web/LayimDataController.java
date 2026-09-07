package org.flowengine.application.im.web;

// 开发时间：2026-09-07
// 作者：chenweihua
// 安全加固：迁移fastjson v1到fastjson2，修复SEC-C5反序列化漏洞
// 变更内容：import com.alibaba.fastjson.JSONArray/JSONObject; -> import com.alibaba.fastjson2.JSONArray/JSONObject;
// API变化：fastjson2的API与v1基本兼容，主要区别在于autoType默认关闭
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.ChatSessionDTO;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.application.im.service.ImAttentionApplicationService;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.application.im.service.ImSysMessageApplicationService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysUserService;
import org.flowengine.im.domain.ImGroupPO;
import org.flowengine.infrastructure.im.mapper.ImGroupMapper;
import org.flowengine.infrastructure.im.mapper.ImSysMsgContentMapper;
import org.flowengine.common.core.domain.R;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.springframework.context.ApplicationContext;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * LayIM 兼容数据接口 Controller
 *
 * 桥接前端 /admin/mmLayIMData/* 接口与新的 DDD 领域模型。
 * 负责会话列表、群组列表、消息发送、系统消息等核心数据的查询与操作。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@RestController
@RequestMapping("/admin/mmLayIMData")
public class LayimDataController {

    private final ImSessionApplicationService sessionApplicationService;
    private final ImMessageApplicationService messageApplicationService;
    private final ImGroupApplicationService groupApplicationService;
    private final ImAttentionApplicationService attentionApplicationService;
    private final ImSysMessageApplicationService sysMessageApplicationService;
    private final ImGroupMapper imGroupMapper;
    private final ImSysMsgContentMapper imSysMsgContentMapper;
    private final ApplicationContext applicationContext;
    private final ISysUserService sysUserService;

    public LayimDataController(
            ImSessionApplicationService sessionApplicationService,
            ImMessageApplicationService messageApplicationService,
            ImGroupApplicationService groupApplicationService,
            ImAttentionApplicationService attentionApplicationService,
            ImSysMessageApplicationService sysMessageApplicationService,
            ImGroupMapper imGroupMapper,
            ImSysMsgContentMapper imSysMsgContentMapper,
            ApplicationContext applicationContext,
            ISysUserService sysUserService) {
        this.sessionApplicationService = sessionApplicationService;
        this.messageApplicationService = messageApplicationService;
        this.groupApplicationService = groupApplicationService;
        this.attentionApplicationService = attentionApplicationService;
        this.sysMessageApplicationService = sysMessageApplicationService;
        this.imGroupMapper = imGroupMapper;
        this.imSysMsgContentMapper = imSysMsgContentMapper;
        this.applicationContext = applicationContext;
        this.sysUserService = sysUserService;
    }

    private Object getSysUserService() {
        try {
            return applicationContext.getBean("flowengineISysUserService");
        } catch (Exception e) {
            try {
                return applicationContext.getBean("iSysUserService");
            } catch (Exception e2) {
                return null;
            }
        }
    }

    private Object selectUserById(Long userId) {
        Object sysUserService = getSysUserService();
        if (sysUserService == null) {
            return null;
        }
        try {
            var method = sysUserService.getClass().getMethod("selectUserById", Long.class);
            return method.invoke(sysUserService, userId);
        } catch (Exception e) {
            log.error("[LayimDataController] Failed to get user info: {}", e.getMessage());
            return null;
        }
    }

    // ========== 初始化 ==========

    /**
     * 获取IM初始化数据（mine + friend + group）
     */
    @GetMapping("/initData")
    public R<JSONObject> initData() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return R.ok(new JSONObject());
        }

        JSONObject jsonData = new JSONObject(6);

        // 当前用户信息
        jsonData.put("mine", buildMineInfo(userId));

        // 好友列表
        jsonData.put("friend", buildFriendList(userId));

        // 群组列表
        jsonData.put("group", buildGroupList(userId));

        return R.ok(jsonData);
    }

    // ========== 会话列表 ==========

    /**
     * 获取用户信息（根据用户ID列表）
     * 用于合并转发时获取消息发送者的用户名
     */
    @GetMapping("/getUsersInfo")
    public R<Map<String, JSONObject>> getUsersInfo(@RequestParam String ids) {
        if (ids == null || ids.isBlank()) {
            return R.ok(Map.of());
        }

        String[] idArray = ids.split(",");
        Map<String, JSONObject> result = new LinkedHashMap<>();

        for (String idStr : idArray) {
            if (idStr == null || idStr.isBlank()) continue;

            try {
                Long userId = Long.parseLong(idStr.trim());
                log.info("[getUsersInfo] 查询用户ID: {}", userId);

                // 直接使用 sysUserService 查询用户
                SysUserVo user = sysUserService.selectUserById(userId);
                log.info("[getUsersInfo] 查询结果: {}", user);

                JSONObject userInfo = new JSONObject();

                if (user != null) {
                    userInfo.put("userName", user.getUserName());
                    userInfo.put("nickName", user.getNickName());
                    // 头像需要处理，SysUserVo 中 avatar 是 Long 类型（OSS ID）
                    userInfo.put("avatar", user.getAvatar());
                    log.info("[getUsersInfo] userName: {}, nickName: {}", user.getUserName(), user.getNickName());
                } else {
                    log.warn("[getUsersInfo] 用户不存在, userId: {}", userId);
                }

                result.put(idStr.trim(), userInfo);
            } catch (Exception e) {
                log.error("[getUsersInfo] 获取用户信息失败, id: {}, error: {}", idStr, e.getMessage(), e);
                result.put(idStr.trim(), new JSONObject());
            }
        }

        return R.ok(result);
    }

    /**
     * 获取会话列表（兼容 LayIM findListLayimUser）
     */
    @GetMapping("/findListLayimUser")
    public R<List<ChatSessionDTO>> findListLayimUser() {
        List<ChatSessionDTO> sessions = sessionApplicationService.findListLayimUser();
        return R.ok(sessions);
    }

    /**
     * 获取群组列表（兼容 LayIM findListLayimGroup）
     * 20260511-陈伟华-新增：修复前端 404
     */
    @GetMapping("/findListLayimGroup")
    public R<List<GroupDTO>> findListLayimGroup() {
        List<GroupDTO> groups = groupApplicationService.getMyGroups();
        return R.ok(groups);
    }

    /**
     * 删除会话
     */
    @RequestMapping(value = "/deleteLayimUser", method = RequestMethod.GET)
    public R<Void> deleteLayimUser(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String toUserId,
            @RequestParam(required = false) String type) {
        String targetId = firstNonBlank(toUserId, id);
        if (targetId == null || targetId.isEmpty()) {
            return R.fail("参数错误");
        }
        sessionApplicationService.removeSession(targetId, type != null ? type : "friend");
        return R.ok();
    }

    /**
     * 置顶会话
     */
    @RequestMapping(value = "/addTopping", method = RequestMethod.GET)
    public R<Void> addTopping(String toUserId) {
        if (toUserId == null || toUserId.isEmpty()) {
            return R.fail("参数错误");
        }
        sessionApplicationService.topSession(toUserId, "friend");
        return R.ok();
    }

    /**
     * 取消置顶
     */
    @RequestMapping(value = "/deleteTopping", method = RequestMethod.GET)
    public R<Void> deleteTopping(String toUserId) {
        if (toUserId == null || toUserId.isEmpty()) {
            return R.fail("参数错误");
        }
        sessionApplicationService.untopSession(toUserId, "friend");
        return R.ok();
    }

    /**
     * 设置免打扰
     */
    @RequestMapping(value = "/setNotDisturb", method = RequestMethod.GET)
    public R<Void> setNotDisturb(
            @RequestParam(required = false) String notDisturb,
            @RequestParam(required = false) String isDisturb,
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String toUserId,
            @RequestParam(required = false) String type) {
        String targetId = firstNonBlank(toUserId, id);
        if (targetId == null || targetId.isEmpty()) {
            return R.fail("参数错误");
        }
        boolean disturb = "1".equals(notDisturb) || "true".equalsIgnoreCase(notDisturb)
            || "1".equals(isDisturb) || "true".equalsIgnoreCase(isDisturb);
        sessionApplicationService.setNotDisturb(targetId, type != null ? type : "friend", disturb);
        return R.ok();
    }

    /**
     * 设置未读
     */
    @RequestMapping(value = "/setUnread", method = RequestMethod.GET)
    public R<Void> setUnread(
            @RequestParam(required = false) String readStatus,
            @RequestParam(required = false) String badge,
            @RequestParam(required = false) String toUserId,
            @RequestParam(required = false) String type) {
        if (toUserId == null || toUserId.isEmpty()) {
            return R.fail("参数错误");
        }
        String chatType = type != null ? type : "friend";
        int badgeNum = 0;
        try {
            if (badge != null && !badge.isBlank()) {
                badgeNum = Integer.parseInt(badge);
            }
        } catch (NumberFormatException ignored) {}

        if ("0".equals(readStatus) || badgeNum <= 0) {
            sessionApplicationService.clearUnread(toUserId, chatType);
        } else {
            sessionApplicationService.markUnread(toUserId, chatType, badgeNum);
        }
        return R.ok();
    }

    /**
     * 清空会话聊天记录（软删除，不物理删除）
     */
    @RequestMapping(value = "/clearChatHistory", method = RequestMethod.GET)
    public R<Void> clearChatHistory(
            @RequestParam(required = false) String sessionId,
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String toUserId,
            @RequestParam(required = false) String type) {
        String targetSessionId = firstNonBlank(sessionId, id, toUserId);
        if (targetSessionId == null || targetSessionId.isBlank()) {
            return R.fail("参数错误");
        }
        messageApplicationService.clearSessionMessages(targetSessionId, type != null ? type : "friend");
        return R.ok();
    }

    // ========== 消息 ==========

    /**
     * 发送消息
     */
    @PostMapping("/message/send")
    public R<MessageDTO> sendMessage(@RequestBody SendMessageCommand command) {
        try {
            MessageDTO result = messageApplicationService.sendMessage(command);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[LayimDataController] Send message failed", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 发送消息（支持文件上传，兼容前端发图）
     */
    @PostMapping(value = "/message/send", consumes = "multipart/form-data")
    public R<MessageDTO> sendMessageWithFile(
            @RequestPart(value = "file", required = false) org.springframework.web.multipart.MultipartFile file,
            @RequestParam(required = false) String content,
            @RequestParam(required = false) String contentType,
            @RequestParam(required = false) String toUserId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String msgId,
            @RequestParam(required = false) String cid) {
        try {
            String fileUrl = null;
            if (file != null && !file.isEmpty()) {
                // 上传文件到存储
                fileUrl = uploadFileToStorage(file);
                log.info("[LayimDataController] 文件上传成功: originalName={}, url={}", 
                    file.getOriginalFilename(), fileUrl);
            }

            // 构建消息内容：图片/文件使用URL作为content
            String messageContent = fileUrl != null ? fileUrl : content;

            SendMessageCommand command = SendMessageCommand.file(
                null,
                toUserId,
                messageContent,
                contentType != null ? contentType : (file != null ? "IMAGE" : "TEXT"),
                type,
                null,
                null,
                null,
                file != null ? file.getOriginalFilename() : null,
                file != null ? file.getSize() : null,
                fileUrl,
                null
            );

            MessageDTO result = messageApplicationService.sendMessage(command);
            if (result != null && fileUrl != null) {
                result.setContent(fileUrl);
                result.setUrl(fileUrl);
                result.setFileUrl(fileUrl);
                result.setFileName(file.getOriginalFilename());
                result.setFileSize(file.getSize());
            }
            return R.ok(result);
        } catch (Exception e) {
            log.error("[LayimDataController] Send message with file failed", e);
            return R.fail(e.getMessage());
        }
    }

    private String uploadFileToStorage(org.springframework.web.multipart.MultipartFile file) throws Exception {
        // ✅ 20260807-修复：改用统一文件存储工具，确保与 WebMvcConfig 的静态资源映射一致
        // 存储路径: {basePath}im/{yyyy-MM}/{uuid}.{suffix}
        // 访问URL: /im/{yyyy-MM}/{uuid}.{suffix}
        String dateDir = java.time.LocalDate.now().format(
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM"));
        String uuid = java.util.UUID.randomUUID().toString().replace("-", "");
        String suffix = extractSuffix(file.getOriginalFilename());
        String savedName = uuid + "." + suffix;

        // 复用统一文件存储工具类
        java.nio.file.Path tempFile = java.nio.file.Files.createTempFile("im-upload-", "." + suffix);
        try {
            file.transferTo(tempFile);

            // 方式1: 尝试使用 FlowEngineFileUploadUtils 统一上传
            try {
                var result = org.flowengine.common.core.utils.FlowEngineFileUploadUtils.upload(
                    file,
                    org.flowengine.common.core.utils.FlowEngineFileUploadUtils.MODULE_IM
                );
                return result.getUrl();  // 注意：方法名是 getUrl()
            } catch (Exception e) {
                log.warn("[LayimDataController] FlowEngineFileUploadUtils 上传失败: {}", e.getMessage());
            }

            // 方式2: 使用 FileStorageUtils 本地存储
            String saveDir = org.flowengine.common.core.utils.FileStorageUtils.ensureDirectory(
                org.flowengine.common.core.utils.FileStorageUtils.MODULE_IM, dateDir);
            java.nio.file.Path destPath = java.nio.file.Paths.get(saveDir, savedName);
            java.nio.file.Files.copy(tempFile, destPath,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            // 返回统一格式的访问路径: /im/{yyyy-MM}/{filename}
            return "/im/" + dateDir + "/" + savedName;
        } finally {
            java.nio.file.Files.deleteIfExists(tempFile);
        }
    }

    private String uploadToOss(java.io.File localFile, String key, String contentType) {
        try {
            var ossUploadService = applicationContext.getBean(IOssUploadService.class);
            byte[] data = java.nio.file.Files.readAllBytes(localFile.toPath());
            return ossUploadService.upload(data, key, localFile.getName());
        } catch (Exception e) {
            log.warn("[LayimDataController] OSS上传失败: {}", e.getMessage());
            throw new RuntimeException("文件上传失败: " + e.getMessage());
        }
    }

    private String extractSuffix(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf(".") + 1).toLowerCase();
    }

    /**
     * 获取聊天记录（兼容旧版接口）
     */
    @GetMapping("/getUserChatlog")
    public R<List<MessageDTO>> getUserChatlog(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String stateDate,
            @RequestParam(required = false) String endDate) {
        List<MessageDTO> messages = messageApplicationService.getUserChatlog(id, type, stateDate, endDate, -1);
        return R.ok(messages);
    }

    /**
     * 获取聊天记录（分页版本）
     */
    @GetMapping("/getUserChatlogLimitNum")
    public R<JSONObject> getUserChatlogLimitNum(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String msgId,
            @RequestParam(required = false) String num) {
        int limit = 50;
        try {
            if (num != null && !num.isEmpty()) {
                limit = Math.min(Integer.parseInt(num), 500);
            }
        } catch (NumberFormatException ignored) {
        }

        List<MessageDTO> messages = messageApplicationService.getChatHistory(id, type, msgId, limit);
        JSONObject result = new JSONObject(3);
        result.put("data", messages);
        result.put("dataSize", messages.size());
        result.put("recentlyDate", messageApplicationService.getRecentlyMsgDate(id, type));

        return R.ok(result);
    }

    /**
     * 标记消息已读
     */
    @PutMapping("/setRead")
    public R<Void> setRead(
            @RequestParam(required = false) String fromUserId,
            @RequestParam(required = false) String type) {
        messageApplicationService.markAsRead(fromUserId, type);
        return R.ok();
    }

    /**
     * 撤回消息
     */
    @RequestMapping(value = "/withdrawData", method = RequestMethod.GET)
    public R<Void> withdrawData(@RequestParam(required = false) String msgId) {
        if (msgId == null || msgId.isEmpty()) {
            return R.fail("消息ID不能为空");
        }
        messageApplicationService.withdrawMessage(msgId);
        return R.ok();
    }

    /**
     * 获取未读消息数
     */
    @GetMapping("/getAllUnread")
    public R<List<ChatSessionDTO>> getAllUnread() {
        return R.ok(List.of());
    }

    /**
     * 获取所有未读消息列表
     */
    @GetMapping("/getAllUnreadList")
    public R<List<MessageDTO>> getAllUnreadList() {
        return R.ok(List.of());
    }

    /**
     * 获取消息阅读详情
     */
    @GetMapping("/getMsgReadInfo")
    public R<Void> getMsgReadInfo(@RequestParam(required = false) String ids) {
        return R.ok();
    }

    // ========== 群组 ==========

    /**
     * 获取我的群列表
     */
    @GetMapping("/getMyGroups")
    public R<List<GroupDTO>> getMyGroups() {
        List<GroupDTO> groups = groupApplicationService.getMyGroups();
        return R.ok(groups);
    }

    /**
     * 获取群组列表
     */
    @GetMapping("/getGroupChatList")
    public R<List<GroupDTO>> getGroupChatList() {
        return R.ok(groupApplicationService.getMyGroups());
    }

    /**
     * 获取群组成员
     */
    @GetMapping("/getGroupUserAll")
    public R<JSONObject> getGroupUserAll(@RequestParam(required = false) String id) {
        if (id == null || id.isEmpty()) {
            return R.ok(new JSONObject().fluentPut("list", "[]").fluentPut("appListJson", ""));
        }

        List<GroupDTO.GroupMemberDTO> members = groupApplicationService.getGroupMembers(id);
        ImGroupPO group = imGroupMapper.selectById(id);

        JSONObject result = new JSONObject(4);
        result.put("list", members);
        result.put("appListJson", group != null ? group.getExtData() : "");
        result.put("apps", "");
        result.put("start", group != null ? "0" : "0");

        return R.ok(result);
    }

    /**
     * 创建群
     */
    @RequestMapping(value = "/saveGroup", method = RequestMethod.POST)
    public R<JSONObject> saveGroup(
            @RequestParam(required = false) String ids,
            @RequestParam(required = false) String groupName,
            @RequestParam(required = false) String appListJson,
            @RequestParam(required = false) String apps,
            @RequestParam(required = false) String start) {
        try {
            if (groupName == null || groupName.isEmpty()) {
                return R.fail("群名称不能为空");
            }
            String groupId = groupApplicationService.createGroup(groupName, ids);
            JSONObject result = new JSONObject();
            result.put("groupId", groupId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[LayimDataController] Create group failed", e);
            return R.fail(e.getMessage());
        }
    }

    /**
     * 更新群信息
     */
    @PutMapping("/updateLayimGroup")
    public R<Void> updateLayimGroup(@RequestBody JSONObject body) {
        String groupId = body.getString("groupId");
        String name = body.getString("name");
        String avatar = body.getString("avatar");
        groupApplicationService.updateGroup(groupId, name, avatar);
        return R.ok();
    }

    /**
     * 添加群成员
     */
    @RequestMapping(value = "/appendGroupUser", method = RequestMethod.POST)
    public R<Void> appendGroupUser(
            @RequestParam(required = false) String addIds,
            @RequestParam(required = false) String groupid,
            @RequestParam(required = false) String addIdNames) {
        if (groupid == null || addIds == null) {
            return R.fail("参数错误");
        }
        int result = groupApplicationService.appendGroupUser(groupid, addIds, addIdNames);
        if (result == 0) {
            return R.ok();
        }
        return R.fail("添加成员失败");
    }

    /**
     * 删除群成员
     */
    @RequestMapping(value = "/deleteGroupUser", method = RequestMethod.GET)
    public R<Void> deleteGroupUser(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String groupId) {
        if (groupId == null || userId == null) {
            return R.fail("参数错误");
        }
        int result = groupApplicationService.deleteGroupUser(groupId, userId);
        if (result == 0) {
            return R.ok();
        } else if (result == -2) {
            return R.fail("不能移除群主");
        }
        return R.fail("删除成员失败");
    }

    /**
     * 设置群权限
     */
    @GetMapping("/setGroupRole")
    public R<Void> setGroupRole(
            @RequestParam(required = false) String userIds,
            @RequestParam(required = false) String posttion,
            @RequestParam(required = false) String groupId) {
        if (groupId == null || userIds == null) {
            return R.fail("参数错误");
        }
        groupApplicationService.setGroupRole(groupId, userIds, posttion);
        return R.ok();
    }

    /**
     * 获取可建群的好友列表
     */
    @GetMapping("/getAddGroupUserList")
    public R<List<GroupDTO.GroupMemberDTO>> getAddGroupUserList() {
        return R.ok(groupApplicationService.getAddGroupUserList());
    }

    /**
     * 获取可追加进群的用户列表
     */
    @GetMapping("/getAppendGroupUser")
    public R<List<GroupDTO.GroupMemberDTO>> getAppendGroupUser(@RequestParam(required = false) String id) {
        return R.ok(groupApplicationService.getAppendGroupUser(id));
    }

    // ========== 关注/好友 ==========

    /**
     * 添加关注
     */
    @PostMapping("/addAttention/{toUserId}")
    public R<Void> addAttention(@PathVariable("toUserId") String toUserId) {
        attentionApplicationService.addAttention(toUserId);
        return R.ok();
    }

    /**
     * 取消关注
     */
    @DeleteMapping("/deleteAttention/{toUserId}")
    public R<Void> deleteAttention(@PathVariable("toUserId") String toUserId) {
        attentionApplicationService.deleteAttention(toUserId);
        return R.ok();
    }

    /**
     * 移除会话
     */
    @DeleteMapping("/removeSession/{toUserId}")
    public R<Void> removeSession(@PathVariable("toUserId") String toUserId) {
        sessionApplicationService.removeSession(toUserId);
        return R.ok();
    }

    /**
     * 获取关注列表
     */
    @GetMapping("/getAttentionList")
    public R<Void> getAttentionList() {
        return R.ok();
    }

    /**
     * 新增聊天窗好友（创建或获取会话）
     */
    @PostMapping("/addLayimUser")
    public R<ChatSessionDTO> addLayimUser(@RequestBody JSONObject body) {
        String toUserId = body.getString("toUserId");
        String type = body.getString("type");
        if (toUserId == null || toUserId.isEmpty()) {
            return R.fail("目标用户ID不能为空");
        }
        try {
            ChatSessionDTO session = sessionApplicationService.findOrCreateSession(toUserId, type);
            return R.ok(session);
        } catch (Exception e) {
            log.error("[LayimDataController] 创建会话失败: {}", e.getMessage());
            return R.fail("创建会话失败: " + e.getMessage());
        }
    }

    /**
     * 聊天窗列表
     */
    @GetMapping("/findListLayimXiaozli")
    public R<List<ChatSessionDTO>> findListLayimXiaozli(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String selectedId) {
        return R.ok(sessionApplicationService.findListLayimUser());
    }

    // ========== 系统消息 ==========

    /**
     * 获取系统消息未读数
     */
    @GetMapping("/getSysMsgUnreadCount")
    public R<Long> getSysMsgUnreadCount() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return R.ok(0L);
        }
        long count = imSysMsgContentMapper.countUnreadByToUserId(String.valueOf(userId));
        return R.ok(count);
    }

    // ========== Helper Methods ==========

    private String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }

    private JSONObject buildMineInfo(Long userId) {
        JSONObject mine = new JSONObject();
        try {
            var user = selectUserById(userId);
            if (user != null) {
                var getUserName = user.getClass().getMethod("getUserName");
                var getAvatar = user.getClass().getMethod("getAvatar");
                var getRemark = user.getClass().getMethod("getRemark");
                mine.put("username", getUserName.invoke(user) != null ? getUserName.invoke(user) : "用户" + userId);
                mine.put("id", userId);
                var avatarVal = getAvatar.invoke(user);
                mine.put("avatar", avatarVal != null ? String.valueOf(avatarVal) : "/image/touxiang.svg");
                mine.put("sign", getRemark.invoke(user) != null ? getRemark.invoke(user) : "");
            } else {
                mine.put("username", "用户" + userId);
                mine.put("id", userId);
                mine.put("avatar", "/image/touxiang.svg");
                mine.put("sign", "");
            }
        } catch (Exception e) {
            mine.put("username", "用户" + userId);
            mine.put("id", userId);
            mine.put("avatar", "/image/touxiang.svg");
            mine.put("sign", "");
        }
        return mine;
    }

    private JSONArray buildFriendList(Long userId) {
        List<ChatSessionDTO> sessions = sessionApplicationService.findListLayimUser();
        JSONArray friends = new JSONArray();

        Map<String, List<ChatSessionDTO>> groupedByType = sessions.stream()
                .filter(s -> "friend".equals(s.getType()))
                .collect(Collectors.groupingBy(s -> s.getType()));

        groupedByType.forEach((type, list) -> {
            JSONObject group = new JSONObject();
            group.put("groupname", "我的好友");
            group.put("id", type);
            JSONArray users = new JSONArray();
            for (ChatSessionDTO s : list) {
                JSONObject user = new JSONObject();
                user.put("username", s.getToUserName());
                user.put("id", s.getToUserId());
                user.put("avatar", s.getToUserPhoto() != null ? s.getToUserPhoto() : "/image/touxiang.svg");
                users.add(user);
            }
            group.put("list", users);
            friends.add(group);
        });

        return friends;
    }

    private JSONArray buildGroupList(Long userId) {
        List<GroupDTO> groups = groupApplicationService.getMyGroups();
        JSONArray result = new JSONArray();
        for (GroupDTO g : groups) {
            JSONObject group = new JSONObject();
            group.put("groupname", g.getGroupName());
            group.put("id", g.getGroupId());
            group.put("avatar", g.getGroupAvatar() != null ? g.getGroupAvatar() : "/image/touxiang.svg");
            result.add(group);
        }
        return result;
    }
}
