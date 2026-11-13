package org.flowengine.filemanager.application.filemanager.service.office;

import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.ticket.ConnectionTicketService;
import org.flowengine.filemanager.domain.model.filemanager.repository.CollabRoomRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261113-chenweihua：oa-office 协同控制面。CRDT 同步在 Node relay（同 OnlyOffice DS 先例），
 * 后端只发票据、按 filemanager 授权定读写、持久化快照。
 *
 * <p>enter 由登录用户调；handshake/snapshot 由 relay 凭共享密钥调（@SaIgnore 在 Controller）。
 * 角色在握手时复核，不信任客户端自报；票据复用 ConnectionTicketService（30s、scope 隔离）。</p>
 */
@Slf4j
@Service
public class OaOfficeCollabService {

    /** 票据用途隔离：与 im/sse/studio 等互不通用 */
    private static final String SCOPE = "office-collab";
    /** room 白名单：只允许 office:<fileId>，防越权与路径注入 */
    private static final Pattern ROOM_PATTERN = Pattern.compile("^office:(\\d+)$");
    /** 快照上限：Yjs 压实快照比 docx 本体小一个数量级，16MB 足够超大文档；防单房间无限膨胀撑爆库 */
    private static final int MAX_SNAPSHOT_BYTES = 16 * 1024 * 1024;

    private final MiniOfficeService miniOfficeService;
    private final ConnectionTicketService connectionTicketService;
    private final CollabRoomRepository collabRoomRepository;
    private final String relaySecret;
    private final String wsUrl;

    public OaOfficeCollabService(MiniOfficeService miniOfficeService,
                                 ConnectionTicketService connectionTicketService,
                                 CollabRoomRepository collabRoomRepository,
                                 @Value("${flowengine.office.collab.relay-secret:}") String relaySecret,
                                 @Value("${flowengine.office.collab.ws-url:ws://127.0.0.1:8790}") String wsUrl) {
        this.miniOfficeService = miniOfficeService;
        this.connectionTicketService = connectionTicketService;
        this.collabRoomRepository = collabRoomRepository;
        this.relaySecret = relaySecret;
        this.wsUrl = wsUrl;
    }

    /** 登录用户进入协同：读权限闸门 + 角色判定 + 短票 */
    public Map<String, Object> enter(Long fileId, String userId, String tokenValue) {
        if (relaySecret == null || relaySecret.isBlank()) {
            throw new ServiceException("协同服务未配置：flowengine.office.collab.relay-secret 缺失", 503);
        }
        if (fileId == null) {
            throw new ServiceException("fileId 不能为空", 400);
        }
        if (!miniOfficeService.hasViewPermission(fileId, userId)) {
            throw new ServiceException("无该文档的查看权限", 403);
        }
        String ticket = connectionTicketService.issue(tokenValue, SCOPE);
        if (ticket == null) {
            throw new ServiceException("登录状态无效", 401);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("wsUrl", wsUrl);
        out.put("room", roomOf(fileId));
        out.put("ticket", ticket);
        out.put("role", miniOfficeService.hasEditPermission(fileId, userId) ? "w" : "r");
        out.put("expiresIn", connectionTicketService.getTimeout());
        return out;
    }

    /** relay 握手验票：密钥 + 票据 + 握手时复核读权限 */
    public Map<String, Object> handshake(String ticket, String room, String secret) {
        checkSecret(secret);
        long fileId = parseRoom(room);
        String token = connectionTicketService.resolve(ticket, SCOPE);
        String userId = token == null ? null : userIdOf(token);
        if (userId == null) {
            throw new ServiceException("票据无效或已过期", 401);
        }
        if (!miniOfficeService.hasViewPermission(fileId, userId)) {
            throw new ServiceException("无该文档的查看权限", 403);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", userId);
        out.put("role", miniOfficeService.hasEditPermission(fileId, userId) ? "w" : "r");
        return out;
    }

    public byte[] snapshot(String room, String secret) {
        checkSecret(secret);
        parseRoom(room);
        return collabRoomRepository.loadSnapshot(room);
    }

    public void saveSnapshot(String room, byte[] data, String secret) {
        checkSecret(secret);
        long fileId = parseRoom(room);
        if (data == null || data.length > MAX_SNAPSHOT_BYTES) {
            throw new ServiceException("快照为空或超过上限", 400);
        }
        collabRoomRepository.saveSnapshot(room, fileId, data);
    }

    private void checkSecret(String secret) {
        // 未配置密钥时一律拒绝（fail-closed），常数时间比较防时序侧信道
        if (relaySecret == null || relaySecret.isBlank() || secret == null
                || !MessageDigest.isEqual(relaySecret.getBytes(StandardCharsets.UTF_8), secret.getBytes(StandardCharsets.UTF_8))) {
            throw new ServiceException("relay 密钥无效", 403);
        }
    }

    private static long parseRoom(String room) {
        Matcher m = ROOM_PATTERN.matcher(room == null ? "" : room);
        if (!m.matches()) {
            throw new ServiceException("非法协同房间", 400);
        }
        return Long.parseLong(m.group(1));
    }

    private static String roomOf(long fileId) {
        return "office:" + fileId;
    }

    /** loginId 可能带租户前缀（tenant:userId），与 StudioCollabWebSocketConfig 同口径 */
    private static String userIdOf(String token) {
        try {
            Object loginId = StpUtil.getLoginIdByToken(token);
            if (loginId == null) {
                return null;
            }
            String raw = String.valueOf(loginId);
            int idx = raw.lastIndexOf(':');
            return idx >= 0 && idx < raw.length() - 1 ? raw.substring(idx + 1) : raw;
        } catch (Exception e) {
            return null;
        }
    }
}