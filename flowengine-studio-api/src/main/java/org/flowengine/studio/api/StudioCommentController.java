package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioCommentApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.model.entity.StudioComment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 评论 REST 接口
 *
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/comment")
@SaCheckLogin
public class StudioCommentController {

    private final StudioCommentApplicationService studioCommentService;
    private final StudioWriteActionPort studioWriteActionPort;

    /**
     * 查询某项目的评论列表
     *
     * @param pageId 可选，传入时只返回该页面的评论；不传则返回项目全部评论
     */
    @GetMapping("/list/{projectId}")
    public R<List<StudioComment>> list(@PathVariable String projectId,
                                       @RequestParam(required = false) String pageId) {
        Long longProjectId = StudioIds.parse(projectId);
        if (longProjectId == null) {
            log.warn("[StudioComment] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        Long longPageId = null;
        if (pageId != null && !pageId.isBlank()) {
            longPageId = StudioIds.parse(pageId);
            if (longPageId == null) {
                log.warn("[StudioComment] 无效的页面ID格式: {}", pageId);
                return R.fail("页面ID格式错误");
            }
        }
        return R.ok(studioCommentService.selectListByProject(longProjectId, longPageId));
    }

    /** 新增评论 / 回复（返回字符串 ID，避免前端 JSON Number 精度丢失） */
    @PostMapping
    public R<String> add(@RequestBody StudioComment entity) {
        // 20261227-chenweihua：新增评论统一委派 Action Gateway（studio.comment.add），
        // 与 AI 原生路径共用同一 Policy / 幂等 / HITL / Outbox / 审计链。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId", StudioRestActionSupport.text(entity.getProjectId()));
        StudioRestActionSupport.putIfNotNull(args, "pageId", StudioRestActionSupport.text(entity.getPageId()));
        StudioRestActionSupport.putIfNotNull(args, "parentId", StudioRestActionSupport.text(entity.getParentId()));
        StudioRestActionSupport.putIfNotNull(args, "nodeId", entity.getNodeId());
        StudioRestActionSupport.putIfNotNull(args, "content", entity.getContent());
        StudioRestActionSupport.putIfNotNull(args, "posX", entity.getPosX());
        StudioRestActionSupport.putIfNotNull(args, "posY", entity.getPosY());
        if (entity.getResolved() != null && !entity.getResolved().isBlank()) {
            args.put("resolved", entity.getResolved().trim());
        }
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.comment.add", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        String commentId = StudioRestActionSupport.text(StudioRestActionSupport.result(outcome), "commentId");
        return R.ok("操作成功", commentId);
    }

    /** 更新评论（改内容 / 标记解决） */
    @PutMapping
    public R<Void> edit(@RequestBody StudioComment entity) {
        // 20261227-chenweihua：更新评论统一委派 Action Gateway（studio.comment.update）。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "commentId", StudioRestActionSupport.text(entity.getId()));
        StudioRestActionSupport.putIfNotNull(args, "content", entity.getContent());
        if (entity.getResolved() != null && !entity.getResolved().isBlank()) {
            args.put("resolved", entity.getResolved().trim());
        }
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.comment.update", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }

    /**
     * 批量删除评论。顶层评论连带回复。
     * 文档 08 §7.4.1 G3。
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioComment] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的评论");
        }
        // 20261227-chenweihua：删除评论统一委派 Action Gateway（studio.comment.delete）。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.comment.delete",
                Map.of("ids", StudioRestActionSupport.stringList(idList)),
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }
}
