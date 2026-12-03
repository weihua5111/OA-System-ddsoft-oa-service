package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioVariableApplicationService;
import org.flowengine.studio.application.dto.StudioVariableBatchRequest;
import org.flowengine.studio.domain.model.entity.StudioVariable;
import org.springframework.web.bind.annotation.*;

import java.util.List;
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

    /** 批量提交变量变更 */
    @PutMapping
    public R<List<StudioVariable>> batchSave(@RequestBody StudioVariableBatchRequest body) {
        return R.ok(studioVariableService.batchSave(body));
    }
}
