/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.application.community.service.CommunityService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.ModelAttribute
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.dto.ArticleCreateDTO;
import org.flowengine.community.application.community.dto.ArticleQueryDTO;
import org.flowengine.community.application.community.dto.CommentCreateDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/fe/community-c/article"})
public class CommunityArticleController {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(CommunityArticleController.class);
    private final CommunityService communityService;

    @GetMapping(value={"/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> list(@ModelAttribute ArticleQueryDTO query) {
        log.info("[Article] \u5206\u9875\u67e5\u8be2\u6587\u7ae0\u5217\u8868, query={}", (Object)query);
        return R.ok((Object)this.communityService.findArticlePage(query));
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="communityArticleQueryLimiter")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Article] \u83b7\u53d6\u6587\u7ae0\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getArticleDetail(id));
    }

    @GetMapping(value={"/my"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> myList(@RequestParam(required=false) String keyword, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        String userId = LoginHelper.getUserId().toString();
        ArticleQueryDTO query = new ArticleQueryDTO();
        query.setKeyword(keyword != null ? keyword : "");
        query.setUserId(userId);
        query.setPageNo(pageNo);
        query.setPageSize(pageSize);
        log.info("[Article] \u67e5\u8be2\u6211\u7684\u6587\u7ae0, userId={}, keyword={}", (Object)userId, (Object)keyword);
        return R.ok((Object)this.communityService.findArticlePage(query));
    }

    @PostMapping(value={"/publish"})
    @RateLimiter(name="communityArticleCreateLimiter")
    public R<?> publish(@Valid @RequestBody ArticleCreateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        log.info("[Article] \u53d1\u5e03\u6587\u7ae0, userId={}, title={}", (Object)userId, (Object)dto.getArticleTitle());
        return R.ok((Object)this.communityService.publishArticle(dto, userId, userName, this.currentUserPhoto()));
    }

    /**
     * 20261019-安全加固（SEC-02-05）：改走 deleteOwnArticle（强制归属校验）。
     *
     * <p>原实现调 deleteArticle，该方法把 userId 只写进 updateBy 审计字段、
     * 完全不参与归属判定 ⇒ 任意登录用户传他人文章 id 即可删除。
     *
     * <p>管理端删除走 CommunityArticleAdminController，仍使用原 deleteArticle
     * （管理员删他人文章是正常业务，由 community:article:remove 权限码把关）。
     */
    @PostMapping(value={"/delete/{id}"})
    public R<?> delete(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Article] \u5220\u9664\u6587\u7ae0, id={}, userId={}", (Object)id, (Object)userId);
        return this.communityService.deleteOwnArticle(id, userId) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    /**
     * 20261019-安全加固（SEC-02-05）：改走 batchDeleteOwnArticles（先按归属收敛再删）。
     * 管理端批量删除仍走 batchDeleteArticles，理由同 {@link #delete}。
     */
    @PostMapping(value={"/batch/delete"})
    public R<?> batchDelete(@RequestBody List<Long> ids) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Article] \u6279\u91cf\u5220\u9664\u6587\u7ae0, userId={}, count={}", (Object)userId, (Object)ids.size());
        return R.ok((Object)this.communityService.batchDeleteOwnArticles(ids, userId));
    }

    @PostMapping(value={"/like/{id}"})
    public R<?> like(@PathVariable Long id) {
        log.info("[Article] \u70b9\u8d5e\u6587\u7ae0, id={}", (Object)id);
        return this.communityService.likeArticle(id) ? R.ok() : R.fail((String)"\u70b9\u8d5e\u5931\u8d25");
    }

    @PostMapping(value={"/share/{id}"})
    public R<?> share(@PathVariable Long id) {
        log.info("[Article] \u5206\u4eab\u6587\u7ae0, id={}", (Object)id);
        return this.communityService.shareArticle(id) ? R.ok() : R.fail((String)"\u5206\u4eab\u5931\u8d25");
    }

    // ✅ R2-C 审计 C-16：批量审核属管理操作，复用后台已注册的 community:article:audit 权限点
    @SaCheckPermission("community:article:audit")
    @PostMapping(value={"/audit"})
    public R<?> audit(@RequestBody Map<String, Object> params) {
        List ids = (List)params.get("ids");
        String auditStatus = (String)params.get("auditStatus");
        String userId = LoginHelper.getUserId().toString();
        log.info("[Article] \u5ba1\u6838\u6587\u7ae0, userId={}, count={}, status={}", new Object[]{userId, ids == null ? 0 : ids.size(), auditStatus});
        return R.ok((Object)this.communityService.batchAuditArticles(ids, auditStatus, userId));
    }

    @GetMapping(value={"/comment/list/{articleId}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> commentList(@PathVariable Long articleId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Article] \u67e5\u8be2\u8bc4\u8bba\u5217\u8868, articleId={}, pageNo={}, pageSize={}", new Object[]{articleId, pageNo, pageSize});
        return R.ok((Object)this.communityService.findCommentPage(articleId, pageNo, pageSize));
    }

    @PostMapping(value={"/comment/publish"})
    @RateLimiter(name="communityCommentLimiter")
    public R<?> publishComment(@Valid @RequestBody CommentCreateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        log.info("[Article] \u53d1\u5e03\u8bc4\u8bba, userId={}, articleId={}", (Object)userId, (Object)dto.getArticleId());
        return R.ok((Object)this.communityService.publishComment(dto, userId, userName, this.currentUserPhoto()));
    }

    private String currentUserPhoto() {
        return null;
    }

    @Generated
    public CommunityArticleController(CommunityService communityService) {
        this.communityService = communityService;
    }
}
