package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.CmsArticleService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CmsArticle;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * CMS 文章控制器（ArticleSelector 选择来源）
 * 路径：/system/cms/article
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feCmsArticleController")
@RequestMapping("/system/cms/article")
@RequiredArgsConstructor
public class CmsArticleController {

    private final CmsArticleService service;

    @SaCheckLogin
    @GetMapping("/list")
    public R<PageVO<CmsArticle>> list(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long columnId) {
        return R.ok(service.page(pageNo, pageSize, keyword, columnId));
    }

    @SaCheckLogin
    @GetMapping("/{id}")
    public R<CmsArticle> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }
}