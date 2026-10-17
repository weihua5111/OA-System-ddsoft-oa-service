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
import org.flowengine.im.domain.model.value.FrontZone;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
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
     * <b>20261017-chenweihua：分区映射已按"数据驱动"落地</b>。
     * 此前本方法建好 4 个分组后从不填充，恒返四组空数组，原因是分区口径无处落脚：
     * {@link org.flowengine.im.domain.model.value.CornerPosition} 取值是
     * TOP_LEFT/TOP_RIGHT/BOTTOM_LEFT/BOTTOM_RIGHT，前端契约（store/modules/systemDesign.ts
     * 的 setImAppList）认的是 top/rightTop/rightCenter/rightBottom，两套词表数量虽同为 4
     * 却无对应关系（BOTTOM_LEFT/BOTTOM_RIGHT 在前端根本没有对应分区），任何映射都是猜测。
     * <p>
     * 现改为由 {@code im_top_left_corner.front_zone} 直接存前端分区值（见迁移
     * {@code V20261017_07__im_top_left_corner_front_zone.sql}），本方法只按该字段分组，
     * 不做任何 corner_position → 分区的推断。分组键取自 {@link FrontZone#values()}，
     * 顺序与前端渲染顺序一致；空值/未知值统一由
     * {@link org.flowengine.im.domain.model.aggregate.ImTopLeftCorner#getFrontZoneOrDefault()}
     * 归一化到 top，保证前端拿到的是 4 个完整分区而不是缺项。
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

            // 按前端分区分组：content → appList
            // 固定四个分区、无配置时 appList 为空数组，前端 setImAppList 按 key 逐个收，
            // 缺任何一组都会让对应区域直接不渲染。
            Map<String, List<ImTopLeftCorner>> grouped = new LinkedHashMap<>();
            for (FrontZone zone : FrontZone.values()) {
                grouped.put(zone.code(), new ArrayList<>());
            }
            for (ImTopLeftCorner corner : corners) {
                grouped.get(corner.getFrontZoneOrDefault().code()).add(corner);
            }

            // 转为前端期望格式
            List<Map<String, Object>> result = grouped.entrySet().stream()
                    .map(e -> {
                        Map<String, Object> group = new LinkedHashMap<>();
                        group.put("content", e.getKey());
                        group.put("appList", e.getValue().stream().map(c -> {
                            Map<String, Object> app = new LinkedHashMap<>();
                            // content 用分区值而非 CornerPosition：前端按同一套 key 消费整个结构，
                            // 这里再混入一套 TOP_LEFT 词表只会让调用方多一次口径转换
                            app.put("content", c.getFrontZoneOrDefault().code());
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
