package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioVariableApplicationService;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 变量 REST（文档 34 §11.4）
 *
 *
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/variable")
@SaCheckLogin
public class StudioVariableController {

    private final StudioVariableApplicationService studioVariableService;

    /** 项目全局变量 */
    @GetMapping("/{projectId}")
    public R<List<StudioVariable>> listGlobal(@PathVariable String projectId) {
        Long longProjectId = StudioIds.parse(projectId);
        if (longProjectId == null) {
            log.warn("[StudioVariable] 无效的项目ID: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioVariableService.listGlobal(longProjectId));
    }

    /** 页面变量 */
    @GetMapping("/page/{pageId}")
    public R<List<StudioVariable>> listByPage(@PathVariable String pageId) {
        Long longPageId = StudioIds.parse(pageId);
        if (longPageId == null) {
            log.warn("[StudioVariable] 无效的页面ID: {}", pageId);
            return R.fail("页面ID格式错误");
        }
        return R.ok(studioVariableService.listByPage(longPageId));
    }

    /**
     * 项目级批量读：一次返回项目下全部「页面级」变量，按 pageId 分组（清单 A2）。
     * <p>
     * 编辑器打开项目时前端原先逐页调 {@code GET /studio/variable/page/{pageId}}（25 页 = 25 个请求），
     * 现在一次拿齐。返回 {@code data} 是 {@code {pageId: [变量...]}} 形态：
     * 键为页 ID 的字符串（雪花 ID 超出 JS 安全整数，必须按字符串给），
     * 值与该页 {@code GET /studio/variable/page/{pageId}} 的返回完全同构；无页面变量的页不会出现。
     * <p>
     * 项目全局变量不在此接口：仍走 {@code GET /studio/variable/{projectId}}，口径不变。
     * 原按页接口保留不动：前端灰度切换期两种调用并存。
     */
    @GetMapping("/project/{projectId}")
    public R<Map<String, List<StudioVariable>>> listPageScopedByProject(@PathVariable String projectId) {
        Long longProjectId = StudioIds.parse(projectId);
        if (longProjectId == null) {
            log.warn("[StudioVariable] 无效的项目ID: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioVariableService.listPageScopedByProject(longProjectId));
    }

    /** 批量提交变量变更 */
    @PutMapping
    public R<List<StudioVariable>> batchSave(@RequestBody StudioVariableBatchRequest body) {
        return R.ok(studioVariableService.batchSave(body));
    }
}
