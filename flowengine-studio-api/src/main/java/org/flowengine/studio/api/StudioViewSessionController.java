package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioViewSessionApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.model.entity.StudioViewSession;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 视口会话 REST 接口（文档 35 §3.3.3）
 * <p>
 * GET 读取当前用户在某项目某页的视口（无记录返回默认原点 + 100% 缩放）；
 * PUT 保存视口（前端平移/缩放停止后防抖调用）。
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/view-session")
@SaCheckLogin
public class StudioViewSessionController {

    private final StudioViewSessionApplicationService studioViewSessionService;
    private final StudioWriteActionPort studioWriteActionPort;

    /** 读取当前用户在某项目某页的视口 */
    @GetMapping("/{projectId}/{pageId}")
    public R<Map<String, Object>> get(@PathVariable String projectId, @PathVariable String pageId) {
        Long longProjectId = StudioIds.parse(projectId);
        Long longPageId = StudioIds.parse(pageId);
        if (longProjectId == null || longPageId == null) {
            log.warn("[StudioViewSession] 无效的项目/页面ID: {}/{}", projectId, pageId);
            return R.fail("项目ID或页面ID格式错误");
        }
        StudioViewSession session = studioViewSessionService.select(longProjectId, longPageId);
        Map<String, Object> body = new HashMap<>(4);
        body.put("x", session.getViewX());
        body.put("y", session.getViewY());
        body.put("zoom", session.getViewZoom());
        return R.ok(body);
    }

    /** 保存当前用户在某项目某页的视口 */
    @PutMapping("/{projectId}/{pageId}")
    public R<Void> put(@PathVariable String projectId, @PathVariable String pageId,
                       @RequestBody Map<String, Object> body) {
        Long longProjectId = StudioIds.parse(projectId);
        Long longPageId = StudioIds.parse(pageId);
        if (longProjectId == null || longPageId == null) {
            log.warn("[StudioViewSession] 无效的项目/页面ID: {}/{}", projectId, pageId);
            return R.fail("项目ID或页面ID格式错误");
        }
        // 20261227-chenweihua：保存视口统一委派 Action Gateway（studio.view.save），
        // 与 AI 原生路径共用同一 Policy / 幂等 / HITL / Outbox / 审计链。
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("projectId", String.valueOf(longProjectId));
        args.put("pageId", String.valueOf(longPageId));
        args.put("x", toDecimal(body.get("x"), BigDecimal.ZERO));
        args.put("y", toDecimal(body.get("y"), BigDecimal.ZERO));
        args.put("zoom", toDecimal(body.get("zoom"), BigDecimal.ONE));
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.view.save", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }

    /** 容忍数字或数字字符串，非法时回退默认值 */
    private BigDecimal toDecimal(Object raw, BigDecimal fallback) {
        if (raw == null) {
            return fallback;
        }
        try {
            if (raw instanceof Number number) {
                return new BigDecimal(number.toString());
            }
            return new BigDecimal(raw.toString().trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}