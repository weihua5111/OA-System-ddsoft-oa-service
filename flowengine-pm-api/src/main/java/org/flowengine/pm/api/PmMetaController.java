package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmMetaApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 公共 meta 接口（20261127-chenweihua，契约 05 §30，登录即可）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/meta")
public class PmMetaController {

    private final PmMetaApplicationService metaService;

    @SaCheckLogin
    @GetMapping("/users")
    public R<List<Map<String, Object>>> users(@RequestParam(required = false) String keyword) {
        return R.ok(metaService.users(keyword));
    }

    @SaCheckLogin
    @GetMapping("/enums")
    public R<Map<String, Object>> enums() {
        return R.ok(metaService.enums());
    }
}