package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.service.SearchGovernanceActionPort;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 权限感知全局搜索：返回可执行 navigate Action 与兼容旧路由。 */
@SaCheckLogin
@RequiredArgsConstructor
@RestController
@RequestMapping("/search")
public class SearchGovernanceController {

    private final SearchGovernanceActionPort port;

    @GetMapping("/global")
    public R<Map<String, Object>> global(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) String route,
                                         @RequestParam(required = false, defaultValue = "classic") String source) {
        return R.ok(port.search(q, route, source));
    }
}