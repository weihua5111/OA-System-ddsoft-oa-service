package org.flowengine.admin.web.admin;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 快速应用（快捷方式）Controller
 * 兼容前端 /sys/appQuickly/* 路径
 *
 */
@Slf4j
@RestController("feAppQuicklyController")
@RequiredArgsConstructor
@RequestMapping("/sys/appQuickly")
@Tag(name = "快速应用", description = "快捷应用管理接口")
@SaCheckLogin
public class AppQuicklyController {

    @GetMapping("/list")
    @Operation(summary = "获取快速应用列表")
    public R<List<Map<String, Object>>> list() {
        log.info("get appQuickly list");
        return R.ok(List.of());
    }

    @PostMapping("/save")
    @Operation(summary = "保存快速应用")
    public R<Void> save(@RequestBody Map<String, Object> params) {
        log.info("save appQuickly: appId={}, appName={}", params.get("appId"), params.get("appName"));
        return R.ok();
    }

    @PostMapping("/del")
    @Operation(summary = "删除快速应用")
    public R<Void> del(@RequestBody Map<String, Object> params) {
        log.info("del appQuickly: id={}", params.get("id"));
        return R.ok();
    }
}
