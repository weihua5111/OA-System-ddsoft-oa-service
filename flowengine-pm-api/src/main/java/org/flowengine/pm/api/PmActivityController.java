package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmActivityApplicationService;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.springframework.web.bind.annotation.*;

/**
 * 活动审计接口（20261127-chenweihua，契约 05 §21，只读）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/activity")
public class PmActivityController {

    private final PmActivityApplicationService activityService;

    @SaCheckPermission("pm:activity:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmActivity>> page(@RequestParam String projectId,
                                             @RequestParam(required = false) String targetType,
                                             @RequestParam(required = false) String targetId,
                                             @RequestParam(defaultValue = "1") Integer pageNum,
                                             @RequestParam(defaultValue = "20") Integer pageSize) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(TableDataInfo.build(activityService.page(pageNum, pageSize, pid, targetType, PmIds.parse(targetId))));
    }
}