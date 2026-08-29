package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.MarketArticleBo;
import org.flowengine.market.admin.domain.entity.MarketArticle;
import org.flowengine.market.admin.service.IMarketArticleService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 营销文章/论坛 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "营销文章管理", description = "营销文章/论坛管理")
@RestController
@RequestMapping("/market/article")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketArticleController extends BaseController {

    private final IMarketArticleService service;

    /**
     * 分页查询论坛帖子列表
     */
    @SaCheckPermission("market:article:list")
    @Operation(summary = "获取论坛帖子列表")
    @GetMapping("/list")
    public R<TableDataInfo<MarketArticle>> list(MarketArticleBo bo, PageQuery pageQuery) {
        IPage<MarketArticle> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取帖子详情
     */
    @SaCheckPermission("market:article:list")
    @Operation(summary = "获取帖子详情")
    @GetMapping("/{id}")
    public R<MarketArticle> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 发布帖子
     */
    @SaCheckPermission("market:article:add")
    @Operation(summary = "发布帖子")
    @Log(title = "营销文章", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody MarketArticleBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改帖子
     */
    @SaCheckPermission("market:article:edit")
    @Operation(summary = "修改帖子")
    @Log(title = "营销文章", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody MarketArticleBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除帖子
     */
    @SaCheckPermission("market:article:remove")
    @Operation(summary = "删除帖子")
    @Log(title = "营销文章", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 点赞
     */
    @SaCheckPermission("market:article:edit")
    @Operation(summary = "点赞")
    @Log(title = "营销文章", businessType = BusinessType.UPDATE)
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable String id) {
        return toAjax(service.like(id));
    }

    /**
     * 置顶
     */
    @SaCheckPermission("market:article:edit")
    @Operation(summary = "置顶")
    @Log(title = "营销文章", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/top")
    public R<Void> top(@PathVariable String id) {
        return toAjax(service.top(id));
    }

    /**
     * 加精
     */
    @SaCheckPermission("market:article:edit")
    @Operation(summary = "加精")
    @Log(title = "营销文章", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/elite")
    public R<Void> elite(@PathVariable String id) {
        return toAjax(service.fine(id));
    }
}
