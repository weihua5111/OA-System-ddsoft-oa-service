package org.flowengine.wiki.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.wiki.api.vo.PageResultVO;
import org.flowengine.wiki.application.dto.ArticleDetailVO;
import org.flowengine.wiki.application.dto.ArticleQuery;
import org.flowengine.wiki.application.dto.ArticleSaveCmd;
import org.flowengine.wiki.application.dto.ArticleVO;
import org.flowengine.wiki.application.dto.VersionVO;
import org.flowengine.wiki.application.service.ArticleApplicationService;
import org.flowengine.wiki.domain.common.PageResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 百科文档接口。
 * 20261127-chenweihua：读端点全员可用（登录态）；写端点挂 wiki:article:edit（默认发给启用角色）；
 * 治理端点（归档/置顶/精华）挂 wiki:admin:edit。
 *
 * <p>isAdmin 口径：超级管理员或持有 wiki:admin:edit 的人——用于放行「编辑/阅读他人未发布文档」，
 * 与 @SaCheckPermission 的写权限是两件事，所以由本类算出布尔值传给应用服务，不重复注解。
 */
@RestController("wikiArticleController")
@RequestMapping("/wiki/article")
@RequiredArgsConstructor
public class WikiArticleController {

    private final ArticleApplicationService articleApplicationService;

    private static final String ADMIN_PERM = "wiki:admin:edit";

    /** 文档分页：空间/目录（含子孙）/关键词/排序；mine=true 只出自己（含草稿） */
    @GetMapping("/page")
    public R<PageResultVO<ArticleVO>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "10") Integer pageSize,
                                           @RequestParam(required = false) String spaceId,
                                           @RequestParam(required = false) String categoryId,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(required = false) String order,
                                           @RequestParam(required = false) String status,
                                           @RequestParam(required = false) Boolean mine) {
        ArticleQuery query = new ArticleQuery();
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setSpaceId(spaceId);
        query.setCategoryId(categoryId);
        query.setKeyword(keyword);
        query.setOrder(order);
        query.setStatus(status);
        query.setMine(mine);
        return R.ok(toVO(articleApplicationService.page(query, LoginHelper.getUserId(), isAdmin())));
    }

    /** 我的文档（含草稿/归档） */
    @GetMapping("/mine")
    public R<PageResultVO<ArticleVO>> mine(@RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "10") Integer pageSize) {
        return R.ok(toVO(articleApplicationService.mine(LoginHelper.getUserId(), pageNum, pageSize)));
    }

    /** 我的收藏 */
    @GetMapping("/favorites")
    public R<PageResultVO<ArticleVO>> favorites(@RequestParam(defaultValue = "1") Integer pageNum,
                                                @RequestParam(defaultValue = "10") Integer pageSize) {
        return R.ok(toVO(articleApplicationService.myFavorites(LoginHelper.getUserId(), pageNum, pageSize)));
    }

    /** 文档详情（默认自增阅读数；编辑页回填传 countRead=false） */
    @GetMapping("/{id}")
    public R<ArticleDetailVO> detail(@PathVariable String id,
                                     @RequestParam(required = false, defaultValue = "true") Boolean countRead) {
        return R.ok(articleApplicationService.detail(WikiIds.require(id, "文档ID"),
                LoginHelper.getUserId(), isAdmin(), !Boolean.FALSE.equals(countRead)));
    }

    /** 版本列表（作者/管理员可见） */
    @GetMapping("/{id}/versions")
    public R<List<VersionVO>> versions(@PathVariable String id) {
        return R.ok(articleApplicationService.versions(WikiIds.require(id, "文档ID"),
                LoginHelper.getUserId(), isAdmin()));
    }

    /** 新建文档（默认草稿） */
    @SaCheckPermission("wiki:article:edit")
    @PostMapping
    public R<String> create(@RequestBody ArticleSaveCmd cmd) {
        Long id = articleApplicationService.create(cmd, LoginHelper.getUserId());
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 编辑文档（作者或管理员；已发布会生成新版本） */
    @SaCheckPermission("wiki:article:edit")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable String id, @RequestBody ArticleSaveCmd cmd) {
        articleApplicationService.update(WikiIds.require(id, "文档ID"), cmd,
                LoginHelper.getUserId(), isAdmin());
        return R.ok();
    }

    /** 删除文档（软删） */
    @SaCheckPermission("wiki:article:edit")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        articleApplicationService.delete(WikiIds.require(id, "文档ID"),
                LoginHelper.getUserId(), isAdmin());
        return R.ok();
    }

    /** 发布文档（草稿 → 已发布，落版本快照） */
    @SaCheckPermission("wiki:article:edit")
    @PostMapping("/{id}/publish")
    public R<Void> publish(@PathVariable String id) {
        articleApplicationService.publish(WikiIds.require(id, "文档ID"),
                LoginHelper.getUserId(), isAdmin());
        return R.ok();
    }

    /** 回滚到指定版本（以该版本内容生成新版本） */
    @SaCheckPermission("wiki:article:edit")
    @PostMapping("/{id}/rollback/{versionNo}")
    public R<Void> rollback(@PathVariable String id, @PathVariable Integer versionNo) {
        articleApplicationService.rollback(WikiIds.require(id, "文档ID"), versionNo,
                LoginHelper.getUserId(), isAdmin());
        return R.ok();
    }

    /** 归档（只读） */
    @SaCheckPermission(ADMIN_PERM)
    @PostMapping("/{id}/archive")
    public R<Void> archive(@PathVariable String id) {
        articleApplicationService.archive(WikiIds.require(id, "文档ID"), LoginHelper.getUserId());
        return R.ok();
    }

    /** 置顶/取消置顶 */
    @SaCheckPermission(ADMIN_PERM)
    @PostMapping("/{id}/top")
    public R<Void> top(@PathVariable String id, @RequestParam Boolean top) {
        articleApplicationService.markTop(WikiIds.require(id, "文档ID"), Boolean.TRUE.equals(top));
        return R.ok();
    }

    /** 精华/取消精华 */
    @SaCheckPermission(ADMIN_PERM)
    @PostMapping("/{id}/essence")
    public R<Void> essence(@PathVariable String id, @RequestParam Boolean essence) {
        articleApplicationService.markEssence(WikiIds.require(id, "文档ID"), Boolean.TRUE.equals(essence));
        return R.ok();
    }

    /** 点赞（幂等） */
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable String id) {
        articleApplicationService.like(WikiIds.require(id, "文档ID"), LoginHelper.getUserId());
        return R.ok();
    }

    /** 取消点赞（幂等） */
    @DeleteMapping("/{id}/like")
    public R<Void> unlike(@PathVariable String id) {
        articleApplicationService.unlike(WikiIds.require(id, "文档ID"), LoginHelper.getUserId());
        return R.ok();
    }

    /** 收藏（幂等） */
    @PostMapping("/{id}/favorite")
    public R<Void> favorite(@PathVariable String id) {
        articleApplicationService.favorite(WikiIds.require(id, "文档ID"), LoginHelper.getUserId());
        return R.ok();
    }

    /** 取消收藏（幂等） */
    @DeleteMapping("/{id}/favorite")
    public R<Void> unfavorite(@PathVariable String id) {
        articleApplicationService.unfavorite(WikiIds.require(id, "文档ID"), LoginHelper.getUserId());
        return R.ok();
    }

    /** 当前请求者是否具备治理权限（超管或 wiki:admin:edit） */
    private static boolean isAdmin() {
        return LoginHelper.isSuperAdmin() || StpUtil.hasPermission(ADMIN_PERM);
    }

    private static <T> PageResultVO<T> toVO(PageResult<T> p) {
        return PageResultVO.of(p.getRows(), p.getTotal(), p.getPageNum(), p.getPageSize());
    }
}
