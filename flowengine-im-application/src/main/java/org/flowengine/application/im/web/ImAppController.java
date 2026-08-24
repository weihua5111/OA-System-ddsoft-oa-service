package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.application.im.service.ImTopLeftCornerApplicationService;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * IM应用列表Controller
 * <p>
 * 兼容oa-jees…系统前端接口：GET /fe/im/app/getImAppList
 *
 * @author 陈伟华
 */
@Slf4j
@Tag(name = "IM应用列表接口", description = "IM应用列表（兼容oa-jees…系统）")
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/app")
public class ImAppController {

    private final ImTopLeftCornerApplicationService cornerService;

    /**
     * 获取IM应用列表（左上角组件按区域分组）
     * <p>
     * 前端期望格式：
     * [{ content: "top", appList: [...] }, { content: "rightTop", appList: [...] }, ...]
     */
    @SaCheckLogin
    @GetMapping("/getImAppList")
    @Operation(summary = "获取IM应用列表", description = "获取当前用户所有应用，按区域分组")
    public R<?> getImAppList() {
        try {
            Long userId = null; // 使用Header中的用户ID
            List<ImTopLeftCorner> corners = cornerService.getActiveCorners(userId);

            // 按区域分组：content → appList
            // 前端 content 值: top / rightTop / rightCenter / rightBottom
            Map<String, List<ImTopLeftCorner>> grouped = new LinkedHashMap<>();
            grouped.put("top", new java.util.ArrayList<>());
            grouped.put("rightTop", new java.util.ArrayList<>());
            grouped.put("rightCenter", new java.util.ArrayList<>());
            grouped.put("rightBottom", new java.util.ArrayList<>());

            // 转为前端期望格式
            List<Map<String, Object>> result = grouped.entrySet().stream()
                    .map(e -> {
                        Map<String, Object> group = new LinkedHashMap<>();
                        group.put("content", e.getKey());
                        group.put("appList", e.getValue().stream().map(c -> {
                            Map<String, Object> app = new LinkedHashMap<>();
                            app.put("content", c.getPosition() != null ? c.getPosition().code() : "");
                            app.put("name", c.getCornerName());
                            app.put("icon", c.getPhoto());
                            app.put("url", c.getCornerUrl());
                            app.put("urlContent", c.getUrlContent());
                            app.put("id", c.getId());
                            app.put("cornerOrder", c.getCornerOrder());
                            app.put("isEnabled", c.getIsEnabled());
                            return app;
                        }).toList());
                        return group;
                    })
                    .toList();

            return R.ok(result);
        } catch (Exception e) {
            log.error("[ImApp] 获取IM应用列表失败: {}", e.getMessage());
            return R.fail("获取IM应用列表失败");
        }
    }
}
