package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioEventApplicationService;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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
     * 批量提交本页事件变更。
     * 冲突时业务码 409（ServiceException.code）。
     */
    @PutMapping
    public R<List<StudioEvent>> batchSave(@RequestBody StudioEventBatchRequest body) {
        return R.ok(studioEventService.batchSave(body));
    }
}
