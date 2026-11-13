package org.flowengine.filemanager.web.office;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.office.OaOfficeCollabService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 20261113-chenweihua：oa-office 协同控制面接口。
 * enter 走全局 Sa-Token 登录校验；handshake/snapshot 只供 relay 凭 X-Relay-Secret 调用
 * （@SaIgnore 放行登录拦截，密钥校验在应用层），不在 security.excludes 里开匿名口。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office/collab")
@Tag(name = "oa-office协同", description = "协同入场票据、relay 握手验票、房间快照持久化")
public class OaOfficeCollabController {

    private static final String RELAY_SECRET_HEADER = "X-Relay-Secret";

    private final OaOfficeCollabService oaOfficeCollabService;

    public OaOfficeCollabController(OaOfficeCollabService oaOfficeCollabService) {
        this.oaOfficeCollabService = oaOfficeCollabService;
    }

    @PostMapping("/enter")
    @Operation(summary = "进入协同", description = "登录+读权限后返回 wsUrl/room/ticket/role")
    public R<Map<String, Object>> enter(@RequestBody(required = false) Map<String, Object> body) {
        try {
            return R.ok(oaOfficeCollabService.enter(fileIdOf(body), LoginHelper.getUserIdStr(), StpUtil.getTokenValue()));
        } catch (Exception e) {
            return fail("进入协同失败", e);
        }
    }

    @SaIgnore
    @PostMapping("/handshake")
    @Operation(summary = "relay 握手验票", description = "relay 凭共享密钥调用；票据换身份并复核读权限")
    public R<Map<String, Object>> handshake(@RequestHeader(value = RELAY_SECRET_HEADER, required = false) String secret,
                                            @RequestBody(required = false) Map<String, Object> body) {
        try {
            return R.ok(oaOfficeCollabService.handshake(stringOf(body, "ticket"), stringOf(body, "room"), secret));
        } catch (Exception e) {
            return fail("协同握手失败", e);
        }
    }

    @SaIgnore
    @GetMapping("/snapshot/{room}")
    @Operation(summary = "读房间快照", description = "relay 凭共享密钥调用；无快照回空体")
    public ResponseEntity<byte[]> snapshot(@PathVariable String room,
                                           @RequestHeader(value = RELAY_SECRET_HEADER, required = false) String secret) {
        try {
            byte[] data = oaOfficeCollabService.snapshot(room, secret);
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(data == null ? new byte[0] : data);
        } catch (Exception e) {
            log.error("[OaCollab] 读快照失败: room={}, {}", room, e.getMessage());
            return ResponseEntity.status(statusOf(e)).build();
        }
    }

    @SaIgnore
    @PutMapping(value = "/snapshot/{room}", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "写房间快照", description = "relay 凭共享密钥调用；body 为 Yjs 快照字节")
    public R<Void> saveSnapshot(@PathVariable String room,
                                @RequestHeader(value = RELAY_SECRET_HEADER, required = false) String secret,
                                @RequestBody byte[] data) {
        try {
            oaOfficeCollabService.saveSnapshot(room, data, secret);
            return R.ok();
        } catch (Exception e) {
            return fail("写快照失败", e);
        }
    }

    private static Long fileIdOf(Map<String, Object> body) {
        Object v = body == null ? null : body.get("fileId");
        if (v instanceof Number n) {
            return n.longValue();
        }
        if (v instanceof String s && s.matches("\\d+")) {
            return Long.parseLong(s);
        }
        return null;
    }

    private static String stringOf(Map<String, Object> body, String key) {
        Object v = body == null ? null : body.get(key);
        return v == null ? null : String.valueOf(v);
    }

    private static int statusOf(Exception e) {
        return e instanceof ServiceException s && s.getCode() != null ? s.getCode() : 500;
    }

    /** 业务异常保留 code；其余只回通用文案，细节留在服务端日志 */
    private static <T> R<T> fail(String action, Exception e) {
        if (e instanceof ServiceException s) {
            return s.getCode() == null ? R.fail(s.getMessage()) : R.fail(s.getCode(), s.getMessage());
        }
        log.error("[OaCollab] {}: {}", action, e.getMessage(), e);
        return R.fail(action);
    }
}