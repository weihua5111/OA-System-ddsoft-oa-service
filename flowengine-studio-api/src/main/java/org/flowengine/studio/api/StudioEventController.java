package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioEventApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.application.dto.StudioEventBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioEvent;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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
    private final StudioWriteActionPort studioWriteActionPort;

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
        // 20261227-chenweihua：事件批量保存统一委派 Action Gateway（studio.event.save），
        // 与 AI 原生路径共用同一 Policy / 幂等 / HITL / Outbox / 审计链。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId", body.getProjectId());
        StudioRestActionSupport.putIfNotNull(args, "pageId", body.getPageId());
        List<Map<String, Object>> upserts = new ArrayList<>();
        if (body.getUpserts() != null) {
            for (StudioEventBatchRequest.StudioEventUpsertItem item : body.getUpserts()) {
                if (item == null) {
                    continue;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                StudioRestActionSupport.putIfNotNull(row, "id", item.getId());
                StudioRestActionSupport.putIfNotNull(row, "tempId", item.getTempId());
                StudioRestActionSupport.putIfNotNull(row, "nodeId", item.getNodeId());
                StudioRestActionSupport.putIfNotNull(row, "scope", item.getScope());
                StudioRestActionSupport.putIfNotNull(row, "trigger", item.getTrigger());
                StudioRestActionSupport.putIfNotNull(row, "triggerParam", item.getTriggerParam());
                StudioRestActionSupport.putIfNotNull(row, "actions", item.getActions());
                StudioRestActionSupport.putIfNotNull(row, "sortNo", item.getSortNo());
                StudioRestActionSupport.putIfNotNull(row, "enabled", item.getEnabled());
                StudioRestActionSupport.putIfNotNull(row, "revision", item.getRevision());
                upserts.add(row);
            }
        }
        args.put("upserts", upserts);
        List<String> deleteIds = new ArrayList<>();
        if (body.getDeleteIds() != null) {
            for (String raw : body.getDeleteIds()) {
                if (raw != null && !raw.isBlank()) {
                    deleteIds.add(raw.trim());
                }
            }
        }
        args.put("deleteIds", deleteIds);
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.event.save", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        // 网关回执 items 不含前端临时 ID，按非空 upserts 同序回填 tempId（与直连 batchSave 返回口径一致）
        List<Map<String, Object>> items = StudioRestActionSupport.mapList(
                StudioRestActionSupport.result(outcome).get("items"));
        List<StudioEvent> out = new ArrayList<>(items.size());
        int tempIndex = 0;
        for (Map<String, Object> item : items) {
            StudioEvent event = new StudioEvent()
                    .setId(StudioRestActionSupport.longValue(item.get("eventId")))
                    .setProjectId(StudioRestActionSupport.longValue(item.get("projectId")))
                    .setPageId(StudioRestActionSupport.longValue(item.get("pageId")))
                    .setNodeId(StudioRestActionSupport.text(item, "nodeId"))
                    .setScope(StudioRestActionSupport.text(item, "scope"))
                    .setTrigger(StudioRestActionSupport.text(item, "trigger"))
                    .setTriggerParam(StudioRestActionSupport.text(item, "triggerParam"))
                    .setActions(StudioRestActionSupport.text(item, "actions"))
                    .setSortNo(StudioRestActionSupport.integerValue(item.get("sortNo")))
                    .setEnabled(StudioRestActionSupport.text(item, "enabled"))
                    .setRevision(StudioRestActionSupport.integerValue(item.get("revision")))
                    .setUpdateTime(StudioRestActionSupport.dateTime(
                            StudioRestActionSupport.text(item, "updateTime")));
            if (tempIndex < upserts.size()) {
                event.setTempId(StudioRestActionSupport.text(upserts.get(tempIndex), "tempId"));
            }
            tempIndex++;
            out.add(event);
        }
        return R.ok(out);
    }
}
