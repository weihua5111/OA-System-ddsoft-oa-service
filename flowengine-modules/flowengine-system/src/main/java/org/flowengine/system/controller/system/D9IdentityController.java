package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.D9IdentityActionPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 统一身份适配 API：挑战登记、核验、绑定、解绑与解析。 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/d9/identity")
public class D9IdentityController {

    private final D9IdentityActionPort port;

    @SaCheckPermission("system:identity:edit")
    @PostMapping("/challenge")
    public R<Map<String, Object>> challenge(@RequestBody Map<String, Object> body) {
        return R.ok(port.createChallenge(str(body.get("provider")), str(body.get("target")), str(body.get("secret"))));
    }

    @SaCheckPermission("system:identity:edit")
    @PostMapping("/verify")
    public R<Map<String, Object>> verify(@RequestBody Map<String, Object> body) {
        return R.ok(port.verifyChallenge(str(body.get("challengeId")), str(body.get("code")), str(body.get("secret"))));
    }

    @SaCheckPermission("system:identity:edit")
    @PostMapping("/link")
    public R<Map<String, Object>> link(@RequestBody Map<String, Object> body) {
        Object rawUserId = body.get("userId");
        Long userId = rawUserId == null ? null : Long.valueOf(String.valueOf(rawUserId));
        return R.ok(port.link(str(body.get("provider")), str(body.get("externalId")), userId,
                str(body.get("challengeId")), str(body.get("code")), str(body.get("secret")),
                str(body.get("requestKey"))));
    }

    @SaCheckPermission("system:identity:edit")
    @PostMapping("/unlink")
    public R<Map<String, Object>> unlink(@RequestBody Map<String, Object> body) {
        return R.ok(port.unlink(str(body.get("provider")), str(body.get("externalId")), str(body.get("requestKey"))));
    }

    @SaCheckPermission("system:identity:query")
    @GetMapping("/resolve")
    public R<Map<String, Object>> resolve(@RequestParam String provider, @RequestParam String externalId) {
        return R.ok(port.resolve(provider, externalId));
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
