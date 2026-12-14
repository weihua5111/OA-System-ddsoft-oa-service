package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioEventApplicationService;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 事件 REST（文档 34 §11.4）
 *
 *
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/event")
@SaCheckLogin
public class StudioEventController {

    private final StudioEventApplicationService studioEventService;

    /** 拿整页事件（含组件事件） */
    @GetMapping("/{pageId}")
    public R<List<StudioEvent>> list(@PathVariable String pageId) {
        Long longPageId = StudioIds.parse(pageId);
        if (longPageId == null) {
            log.warn("[StudioEvent] 无效的页面ID: {}", pageId);
            return R.fail("页面ID格式错误");
        }
        return R.ok(studioEventService.listByPage(longPageId));
    }

    /**
     * 项目级批量读：一次返回项目下全部事件，按 pageId 分组（清单 A2）。
     * <p>
     * 编辑器打开项目时前端原先逐页调 {@code GET /studio/event/{pageId}}（25 页 = 25 个请求），
     * 现在一次拿齐。返回 {@code data} 是 {@code {pageId: [事件...]}} 形态：
     * 键为页 ID 的字符串（雪花 ID 超出 JS 安全整数，必须按字符串给），
     * 值与该页 {@code GET /studio/event/{pageId}} 的返回完全同构；无事件的页不会出现在结果里。
     * <p>
     * 原按页接口保留不动：前端灰度切换期两种调用并存，老版本前端行为不受影响。
     */
    @GetMapping("/project/{projectId}")
    public R<Map<String, List<StudioEvent>>> listByProject(@PathVariable String projectId) {
        Long longProjectId = StudioIds.parse(projectId);
        if (longProjectId == null) {
            log.warn("[StudioEvent] 无效的项目ID: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioEventService.listByProject(longProjectId));
    }

    /**
     * 批量提交本页事件变更。
     * 冲突时业务码 409（ServiceException.code）。
     */
    @PutMapping
    public R<List<StudioEvent>> batchSave(@RequestBody StudioEventBatchRequest body) {
        return R.ok(studioEventService.batchSave(body));
    }
}
