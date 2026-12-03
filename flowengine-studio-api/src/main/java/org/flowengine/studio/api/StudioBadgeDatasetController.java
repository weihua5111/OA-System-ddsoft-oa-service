package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioBadgeDatasetApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 徽章命名数据集。只按已注册 id 查询，请求体里的 SQL 一律不执行。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/badge/dataset")
@SaCheckLogin
public class StudioBadgeDatasetController {

    private final StudioBadgeDatasetApplicationService badgeDatasetService;

    @GetMapping
    public R<Map<String, Object>> query(@RequestParam String datasetId, @RequestParam String projectId) {
        if (datasetId == null || !datasetId.matches("^[A-Za-z][A-Za-z0-9_-]{0,63}$")) {
            return R.fail("数据集 id 不合法");
        }
        if (!badgeDatasetService.known(datasetId)) {
            return R.fail("未注册的数据集");
        }
        Long id = StudioIds.parse(projectId);
        if (id == null) {
            log.warn("[StudioBadge] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        Map<String, Object> row = badgeDatasetService.query(datasetId, id);
        if (row == null) {
            return R.fail("数据集查询失败");
        }
        return R.ok(row);
    }
}
