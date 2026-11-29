package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmSearchApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 全局搜索接口（20261127-chenweihua，契约 05 §28，登录即可）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/search")
public class PmSearchController {

    private final PmSearchApplicationService searchService;

    @SaCheckLogin
    @GetMapping
    public R<Map<String, Object>> search(@RequestParam String keyword,
                                         @RequestParam(required = false) List<String> types,
                                         @RequestParam(required = false) Integer pageNum,
                                         @RequestParam(required = false) Integer pageSize) {
        return R.ok(searchService.search(keyword, types, pageNum, pageSize));
    }
}