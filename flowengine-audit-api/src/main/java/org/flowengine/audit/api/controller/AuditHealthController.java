package org.flowengine.audit.api.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 内控审计子系统健康探针（匿名可访问，仅返回模块名/状态/时间，不泄露任何业务数据）。
 * 前端演示/后台切换开关用它探测后台是否就绪。
 */
@RestController
@RequestMapping("/audit/v1/health")
public class AuditHealthController {

    @SaIgnore
    @GetMapping
    public R<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("module", "audit");
        body.put("status", "UP");
        body.put("wave", "W0-W1");
        body.put("time", LocalDateTime.now().toString());
        return R.ok(body);
    }
}