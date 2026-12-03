package org.flowengine.oaproject.controller.task;

import org.flowengine.common.core.domain.R;
import org.flowengine.oaproject.task.application.service.OaTaskSearchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 任务全文检索（P2-13）
 *
 */
@RestController
@RequestMapping("/oa/task/search")
@SaCheckLogin
public class OaTaskSearchController extends OaTaskBaseController {

    private final OaTaskSearchService searchService;

    public OaTaskSearchController(OaTaskSearchService searchService) {
        this.searchService = searchService;
    }

    @GetMapping
    public R<?> search(@RequestParam String keyword, @RequestParam(defaultValue = "30") Integer limit) {
        return R.ok(searchService.search(keyword, limit));
    }
}