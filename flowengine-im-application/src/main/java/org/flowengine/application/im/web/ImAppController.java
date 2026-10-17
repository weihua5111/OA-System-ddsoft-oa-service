package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.application.im.service.ImTopLeftCornerApplicationService;
import org.flowengine.im.domain.model.aggregate.ImTopLeftCorner;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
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
    private final ImSecurityUtil securityUtil;

    /**
     * 获取IM应用列表（左上角组件按区域分组）
     * <p>
     * 前端期望格式：
     * [{ content: "top", appList: [...] }, { content: "rightTop", appList: [...] }, ...]
     * <p>
     * 20261016-chenweihua：把写死的 {@code Long userId = null} 改为取当前登录用户。
     * 原代码注释声称"使用 Header 中的用户ID"但根本没有读 Header，导致查询始终以
     * null 身份执行，结果不可预期且存在越权风险。
     * <p>
     * <b>本方法目前仍只返回 4 个空分组</b>：{@code grouped} 建好后从未把
     * {@code corners} 分发进去。这不是笔误而是分区口径不一致——
     * {@link org.flowengine.im.domain.model.value.CornerPosition} 的取值是
     * TOP_LEFT/TOP_RIGHT/BOTTOM_LEFT/BOTTOM_RIGHT，而前端契约（store/modules/systemDesign.ts）
     * 认的是 top/rightTop/rightCenter/rightBottom，二者不是同一套分区概念，
     * 在没有产品口径前不做猜测性映射。此处仅修身份来源，映射问题另行确认。
     */
    @SaCheckLogin
    @GetMapping("/getImAppList")
    @Operation(summary = "获取IM应用列表", description = "获取当前用户所有应用，按区域分组")
    public R<?> getImAppList() {
        // 20261017-chenweihua-修正：原先这段在 try 里，抛出的 NotLoginException 会被下面的
        // catch(Exception) 吞掉，最终回 HTTP 200 + body code 500 —— 前端不会跳登录，
        // 只会当成服务端故障反复重试。取身份必须放在 try 之外，让异常交给全局处理器转 401。
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new NotLoginException("未登录", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
        }
        try {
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
