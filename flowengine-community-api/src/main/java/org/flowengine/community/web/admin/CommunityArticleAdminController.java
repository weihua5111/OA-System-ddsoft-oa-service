/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckPermission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.log.annotation.Log
 *  org.flowengine.common.log.enums.BusinessType
 *  org.flowengine.community.application.community.service.CommunityService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.validation.annotation.Validated
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.community.application.community.dto.ArticleCreateDTO;
import org.flowengine.community.application.community.dto.ArticleQueryDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value={"/fe/community-c/admin/article"})
@Tag(name="\u793e\u533a\u6587\u7ae0\u7ba1\u7406", description="\u793e\u533a\u6587\u7ae0\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class CommunityArticleAdminController {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(CommunityArticleAdminController.class);
    private final CommunityService communityService;

    @GetMapping(value={"/list"})
    @SaCheckPermission(value={"community:article:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u6587\u7ae0\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u6587\u7ae0\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u680f\u76ee\u3001\u5206\u7c7b\u3001\u72b6\u6001\u7b5b\u9009")
    public R<?> list(@Validated ArticleQueryDTO query) {
        log.info("[Admin-Article] \u5206\u9875\u67e5\u8be2\u6587\u7ae0\u5217\u8868, query={}", (Object)query);
        return R.ok((Object)this.communityService.findArticlePage(query));
    }

    @GetMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:article:query"})
    @Operation(summary="\u83b7\u53d6\u6587\u7ae0\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u6587\u7ae0\u8be6\u60c5")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Admin-Article] \u83b7\u53d6\u6587\u7ae0\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getArticleDetail(id));
    }

    @PostMapping
    @SaCheckPermission(value={"community:article:add"})
    @Operation(summary="\u65b0\u589e\u6587\u7ae0", description="\u521b\u5efa\u65b0\u6587\u7ae0")
    @Log(title="\u793e\u533a\u6587\u7ae0", businessType=BusinessType.INSERT)
    public R<?> add(@Valid @RequestBody ArticleCreateDTO dto) {
        String userId = this.currentUserId();
        String userName = this.currentUserName();
        String userPhoto = this.currentUserPhoto();
        log.info("[Admin-Article] \u65b0\u589e\u6587\u7ae0, title={}, operator={}", (Object)dto.getArticleTitle(), (Object)userId);
        return R.ok((Object)this.communityService.publishArticle(dto, userId, userName, userPhoto));
    }

    @PutMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:article:edit"})
    @Operation(summary="\u4fee\u6539\u6587\u7ae0", description="\u4fee\u6539\u6587\u7ae0\u4fe1\u606f")
    @Log(title="\u793e\u533a\u6587\u7ae0", businessType=BusinessType.UPDATE)
    public R<?> update(@PathVariable Long id, @Valid @RequestBody ArticleCreateDTO dto) {
        dto.setId(id);
        String userId = this.currentUserId();
        log.info("[Admin-Article] \u4fee\u6539\u6587\u7ae0, id={}, title={}, operator={}", new Object[]{id, dto.getArticleTitle(), userId});
        return this.communityService.updateArticle(id, dto) ? R.ok() : R.fail((String)"\u4fee\u6539\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:article:remove"})
    @Operation(summary="\u5220\u9664\u6587\u7ae0", description="\u5220\u9664\u6587\u7ae0\uff08\u8f6f\u5220\u9664\uff09")
    @Log(title="\u793e\u533a\u6587\u7ae0", businessType=BusinessType.DELETE)
    public R<?> delete(@PathVariable Long id) {
        String userId = this.currentUserId();
        log.info("[Admin-Article] \u5220\u9664\u6587\u7ae0, id={}, operator={}", (Object)id, (Object)userId);
        return this.communityService.deleteArticle(id, userId) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @DeleteMapping(value={"/batch"})
    @SaCheckPermission(value={"community:article:remove"})
    @Operation(summary="\u6279\u91cf\u5220\u9664\u6587\u7ae0", description="\u6279\u91cf\u5220\u9664\u6587\u7ae0")
    @Log(title="\u793e\u533a\u6587\u7ae0", businessType=BusinessType.DELETE)
    public R<?> batchDelete(@RequestBody List<Long> ids) {
        String userId = this.currentUserId();
        log.info("[Admin-Article] \u6279\u91cf\u5220\u9664\u6587\u7ae0, count={}, operator={}", (Object)ids.size(), (Object)userId);
        return R.ok((Object)this.communityService.batchDeleteArticles(ids, userId));
    }

    @PutMapping(value={"/audit"})
    @SaCheckPermission(value={"community:article:audit"})
    @Operation(summary="\u5ba1\u6838\u6587\u7ae0", description="\u6279\u91cf\u5ba1\u6838\u6587\u7ae0")
    @Log(title="\u793e\u533a\u6587\u7ae0", businessType=BusinessType.UPDATE)
    public R<?> audit(@RequestBody Map<String, Object> params) {
        List ids = (List)params.get("ids");
        String auditStatus = (String)params.get("auditStatus");
        String userId = this.currentUserId();
        log.info("[Admin-Article] \u5ba1\u6838\u6587\u7ae0, ids={}, status={}, operator={}", new Object[]{ids, auditStatus, userId});
        return R.ok((Object)this.communityService.batchAuditArticles(ids, auditStatus, userId));
    }

    @PutMapping(value={"/top/{id}"})
    @SaCheckPermission(value={"community:article:edit"})
    @Operation(summary="\u6587\u7ae0\u7f6e\u9876", description="\u8bbe\u7f6e/\u53d6\u6d88\u6587\u7ae0\u7f6e\u9876")
    @Log(title="\u793e\u533a\u6587\u7ae0", businessType=BusinessType.UPDATE)
    public R<?> top(@PathVariable Long id, @RequestParam(defaultValue="1") String topFlag) {
        log.info("[Admin-Article] \u6587\u7ae0\u7f6e\u9876, id={}, topFlag={}", (Object)id, (Object)topFlag);
        return this.communityService.updateArticleTop(id, "1".equals(topFlag)) ? R.ok() : R.fail((String)"\u64cd\u4f5c\u5931\u8d25");
    }

    @PutMapping(value={"/elite/{id}"})
    @SaCheckPermission(value={"community:article:edit"})
    @Operation(summary="\u6587\u7ae0\u52a0\u7cbe", description="\u8bbe\u7f6e/\u53d6\u6d88\u6587\u7ae0\u52a0\u7cbe")
    @Log(title="\u793e\u533a\u6587\u7ae0", businessType=BusinessType.UPDATE)
    public R<?> elite(@PathVariable Long id, @RequestParam(defaultValue="1") String eliteFlag) {
        log.info("[Admin-Article] \u6587\u7ae0\u52a0\u7cbe, id={}, eliteFlag={}", (Object)id, (Object)eliteFlag);
        return this.communityService.updateArticleElite(id, "1".equals(eliteFlag)) ? R.ok() : R.fail((String)"\u64cd\u4f5c\u5931\u8d25");
    }

    @GetMapping(value={"/statistics"})
    @SaCheckPermission(value={"community:article:list"})
    @Operation(summary="\u83b7\u53d6\u6587\u7ae0\u7edf\u8ba1", description="\u83b7\u53d6\u6587\u7ae0\u7edf\u8ba1\u6570\u636e")
    public R<?> statistics() {
        log.info("[Admin-Article] \u83b7\u53d6\u6587\u7ae0\u7edf\u8ba1");
        return R.ok((Object)this.communityService.getArticleStatistics());
    }

    @GetMapping(value={"/my"})
    @SaCheckPermission(value={"community:article:list"})
    @Operation(summary="\u6211\u7684\u6587\u7ae0\u5217\u8868", description="\u83b7\u53d6\u5f53\u524d\u7528\u6237\u7684\u6587\u7ae0\u5217\u8868")
    public R<?> myList(@RequestParam(required=false) String keyword, @RequestParam(required=false, defaultValue="1") int pageNo, @RequestParam(required=false, defaultValue="20") int pageSize) {
        ArticleQueryDTO query = new ArticleQueryDTO();
        query.setKeyword(keyword);
        query.setPageNo(pageNo);
        query.setPageSize(pageSize);
        return R.ok((Object)this.communityService.findArticlePage(query));
    }

    @GetMapping(value={"/comment/list/{articleId}"})
    @SaCheckPermission(value={"community:article:query"})
    @Operation(summary="\u83b7\u53d6\u6587\u7ae0\u8bc4\u8bba\u5217\u8868", description="\u83b7\u53d6\u6307\u5b9a\u6587\u7ae0\u7684\u8bc4\u8bba\u5217\u8868")
    public R<?> commentList(@PathVariable Long articleId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Article] \u83b7\u53d6\u6587\u7ae0\u8bc4\u8bba\u5217\u8868, articleId={}", (Object)articleId);
        return R.ok((Object)this.communityService.findCommentPage(articleId, pageNo, pageSize));
    }

    @DeleteMapping(value={"/comment/{id}"})
    @SaCheckPermission(value={"community:article:remove"})
    @Operation(summary="\u5220\u9664\u8bc4\u8bba", description="\u5220\u9664\u6587\u7ae0\u8bc4\u8bba")
    @Log(title="\u793e\u533a\u6587\u7ae0\u8bc4\u8bba", businessType=BusinessType.DELETE)
    public R<?> deleteComment(@PathVariable Long id) {
        log.info("[Admin-Article] \u5220\u9664\u8bc4\u8bba, id={}", (Object)id);
        return this.communityService.deleteComment(id) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    private String currentUserId() {
        try {
            return String.valueOf(LoginHelper.getUserId());
        }
        catch (Exception e) {
            throw new IllegalStateException("\u672a\u83b7\u53d6\u5230\u767b\u5f55\u7ba1\u7406\u5458\u4fe1\u606f\uff0c\u8bf7\u5148\u767b\u5f55", e);
        }
    }

    private String currentUserName() {
        try {
            return LoginHelper.getUsername();
        }
        catch (Exception e) {
            throw new IllegalStateException("\u672a\u83b7\u53d6\u5230\u767b\u5f55\u7ba1\u7406\u5458\u4fe1\u606f\uff0c\u8bf7\u5148\u767b\u5f55", e);
        }
    }

    private String currentUserPhoto() {
        return null;
    }

    @Generated
    public CommunityArticleAdminController(CommunityService communityService) {
        this.communityService = communityService;
    }
}
