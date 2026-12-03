package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioCommentApplicationService;
import org.flowengine.studio.domain.model.entity.StudioComment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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
        Long id = studioCommentService.insert(entity);
        // 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 更新评论（改内容 / 标记解决） */
    @PutMapping
    public R<Void> edit(@RequestBody StudioComment entity) {
        studioCommentService.update(entity);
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
        studioCommentService.deleteByIds(idList);
        return R.ok();
    }
}
