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
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.community.application.community.dto.ArticleCreateDTO;
import org.flowengine.community.application.community.dto.ArticleQueryDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.application.knowledge.dto.KnowledgeClassSaveRequest;
import org.flowengine.community.application.knowledge.dto.KnowledgeColumnSaveRequest;
import org.flowengine.community.application.knowledge.service.IKnowledgeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
@RequestMapping(value={"/fe/community-c/admin/knowledge"})
@Tag(name="\u77e5\u8bc6\u5e93\u7ba1\u7406", description="\u77e5\u8bc6\u5e93\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class CommunityKnowledgeAdminController {
    private static final Logger log = LoggerFactory.getLogger(CommunityKnowledgeAdminController.class);
    private final IKnowledgeService knowledgeService;
    private final CommunityService communityService;

    @GetMapping(value={"/column/list"})
    @SaCheckPermission(value={"community:knowledge:column:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u680f\u76ee\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u680f\u76ee\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u6a21\u5757\u7b5b\u9009")
    public R<?> columnList(@RequestParam(required=false) String keyword, @RequestParam(required=false) String moduleId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Knowledge] \u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u680f\u76ee\u5217\u8868, keyword={}, moduleId={}, pageNo={}, pageSize={}", new Object[]{keyword, moduleId, pageNo, pageSize});
        return R.ok(this.knowledgeService.findColumnPage(keyword, moduleId, pageNo, pageSize));
    }

    @GetMapping(value={"/column/{id}"})
    @SaCheckPermission(value={"community:knowledge:column:query"})
    @Operation(summary="\u83b7\u53d6\u77e5\u8bc6\u680f\u76ee\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u77e5\u8bc6\u680f\u76ee\u8be6\u60c5\uff0c\u5305\u542b\u7528\u6237\u6743\u9650\u4fe1\u606f")
    public R<?> columnDetail(@PathVariable String id) {
        log.info("[Admin-Knowledge] \u83b7\u53d6\u77e5\u8bc6\u680f\u76ee\u8be6\u60c5, id={}", (Object)id);
        return R.ok(this.knowledgeService.getColumnDetail(id));
    }

    @GetMapping(value={"/column/module/{moduleId}"})
    @SaCheckPermission(value={"community:knowledge:column:list"})
    @Operation(summary="\u6839\u636e\u6a21\u5757ID\u67e5\u8be2\u680f\u76ee", description="\u6839\u636e\u6a21\u5757ID\u67e5\u8be2\u6240\u6709\u680f\u76ee")
    public R<?> columnsByModule(@PathVariable String moduleId) {
        log.info("[Admin-Knowledge] \u6839\u636e\u6a21\u5757ID\u67e5\u8be2\u680f\u76ee, moduleId={}", (Object)moduleId);
        return R.ok(this.knowledgeService.findColumnsByModuleId(moduleId));
    }

    @PostMapping(value={"/column"})
    @SaCheckPermission(value={"community:knowledge:column:add"})
    @Operation(summary="\u521b\u5efa\u77e5\u8bc6\u680f\u76ee", description="\u521b\u5efa\u65b0\u7684\u77e5\u8bc6\u680f\u76ee")
    @Log(title="\u77e5\u8bc6\u680f\u76ee", businessType=BusinessType.INSERT)
    public R<?> createColumn(@Valid @RequestBody KnowledgeColumnSaveRequest request) {
        log.info("[Admin-Knowledge] \u521b\u5efa\u77e5\u8bc6\u680f\u76ee, request={}", (Object)request);
        return R.ok((Object)this.knowledgeService.createColumn(request, "admin", "\u7ba1\u7406\u5458"));
    }

    @PutMapping(value={"/column/{id}"})
    @SaCheckPermission(value={"community:knowledge:column:edit"})
    @Operation(summary="\u66f4\u65b0\u77e5\u8bc6\u680f\u76ee", description="\u4fee\u6539\u77e5\u8bc6\u680f\u76ee\u4fe1\u606f")
    @Log(title="\u77e5\u8bc6\u680f\u76ee", businessType=BusinessType.UPDATE)
    public R<?> updateColumn(@PathVariable String id, @Valid @RequestBody KnowledgeColumnSaveRequest request) {
        log.info("[Admin-Knowledge] \u66f4\u65b0\u77e5\u8bc6\u680f\u76ee, id={}", (Object)id);
        return this.knowledgeService.updateColumn(id, request, "admin", "\u7ba1\u7406\u5458") ? R.ok() : R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @DeleteMapping(value={"/column/{id}"})
    @SaCheckPermission(value={"community:knowledge:column:remove"})
    @Operation(summary="\u5220\u9664\u77e5\u8bc6\u680f\u76ee", description="\u5220\u9664\u77e5\u8bc6\u680f\u76ee")
    @Log(title="\u77e5\u8bc6\u680f\u76ee", businessType=BusinessType.DELETE)
    public R<?> deleteColumn(@PathVariable String id) {
        log.info("[Admin-Knowledge] \u5220\u9664\u77e5\u8bc6\u680f\u76ee, id={}", (Object)id);
        return this.knowledgeService.deleteColumn(id, "admin") ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @DeleteMapping(value={"/column"})
    @SaCheckPermission(value={"community:knowledge:column:remove"})
    @Operation(summary="\u6279\u91cf\u5220\u9664\u77e5\u8bc6\u680f\u76ee", description="\u6279\u91cf\u5220\u9664\u77e5\u8bc6\u680f\u76ee")
    @Log(title="\u77e5\u8bc6\u680f\u76ee", businessType=BusinessType.DELETE)
    public R<?> deleteColumns(@RequestBody List<String> ids) {
        log.info("[Admin-Knowledge] \u6279\u91cf\u5220\u9664\u77e5\u8bc6\u680f\u76ee, ids={}", ids);
        return R.ok((Object)this.knowledgeService.deleteColumns(ids, "admin"));
    }

    @GetMapping(value={"/class/list"})
    @SaCheckPermission(value={"community:knowledge:class:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u5206\u7c7b\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u5206\u7c7b\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u680f\u76ee\u3001\u6a21\u5757\u7b5b\u9009")
    public R<?> classList(@RequestParam(required=false) String keyword, @RequestParam(required=false) String columnId, @RequestParam(required=false) String moduleId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Knowledge] \u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u5206\u7c7b\u5217\u8868, keyword={}, columnId={}, moduleId={}, pageNo={}, pageSize={}", new Object[]{keyword, columnId, moduleId, pageNo, pageSize});
        return R.ok(this.knowledgeService.findClassPage(keyword, columnId, moduleId, pageNo, pageSize));
    }

    @GetMapping(value={"/class/{id}"})
    @SaCheckPermission(value={"community:knowledge:class:query"})
    @Operation(summary="\u83b7\u53d6\u77e5\u8bc6\u5206\u7c7b\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u77e5\u8bc6\u5206\u7c7b\u8be6\u60c5\uff0c\u5305\u542b\u7528\u6237\u6743\u9650\u4fe1\u606f")
    public R<?> classDetail(@PathVariable String id) {
        log.info("[Admin-Knowledge] \u83b7\u53d6\u77e5\u8bc6\u5206\u7c7b\u8be6\u60c5, id={}", (Object)id);
        return R.ok(this.knowledgeService.getClassDetail(id));
    }

    @GetMapping(value={"/class/column/{columnId}"})
    @SaCheckPermission(value={"community:knowledge:class:list"})
    @Operation(summary="\u6839\u636e\u680f\u76eeID\u67e5\u8be2\u5206\u7c7b", description="\u6839\u636e\u680f\u76eeID\u67e5\u8be2\u6240\u6709\u5206\u7c7b")
    public R<?> classesByColumn(@PathVariable String columnId) {
        log.info("[Admin-Knowledge] \u6839\u636e\u680f\u76eeID\u67e5\u8be2\u5206\u7c7b, columnId={}", (Object)columnId);
        return R.ok(this.knowledgeService.findClassesByColumnId(columnId));
    }

    @PostMapping(value={"/class"})
    @SaCheckPermission(value={"community:knowledge:class:add"})
    @Operation(summary="\u521b\u5efa\u77e5\u8bc6\u5206\u7c7b", description="\u521b\u5efa\u65b0\u7684\u77e5\u8bc6\u5206\u7c7b")
    @Log(title="\u77e5\u8bc6\u5206\u7c7b", businessType=BusinessType.INSERT)
    public R<?> createClass(@Valid @RequestBody KnowledgeClassSaveRequest request) {
        log.info("[Admin-Knowledge] \u521b\u5efa\u77e5\u8bc6\u5206\u7c7b, request={}", (Object)request);
        return R.ok((Object)this.knowledgeService.createClass(request, "admin", "\u7ba1\u7406\u5458"));
    }

    @PutMapping(value={"/class/{id}"})
    @SaCheckPermission(value={"community:knowledge:class:edit"})
    @Operation(summary="\u66f4\u65b0\u77e5\u8bc6\u5206\u7c7b", description="\u4fee\u6539\u77e5\u8bc6\u5206\u7c7b\u4fe1\u606f")
    @Log(title="\u77e5\u8bc6\u5206\u7c7b", businessType=BusinessType.UPDATE)
    public R<?> updateClass(@PathVariable String id, @Valid @RequestBody KnowledgeClassSaveRequest request) {
        log.info("[Admin-Knowledge] \u66f4\u65b0\u77e5\u8bc6\u5206\u7c7b, id={}", (Object)id);
        return this.knowledgeService.updateClass(id, request, "admin", "\u7ba1\u7406\u5458") ? R.ok() : R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @DeleteMapping(value={"/class/{id}"})
    @SaCheckPermission(value={"community:knowledge:class:remove"})
    @Operation(summary="\u5220\u9664\u77e5\u8bc6\u5206\u7c7b", description="\u5220\u9664\u77e5\u8bc6\u5206\u7c7b")
    @Log(title="\u77e5\u8bc6\u5206\u7c7b", businessType=BusinessType.DELETE)
    public R<?> deleteClass(@PathVariable String id) {
        log.info("[Admin-Knowledge] \u5220\u9664\u77e5\u8bc6\u5206\u7c7b, id={}", (Object)id);
        return this.knowledgeService.deleteClass(id, "admin") ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/article/list"})
    @SaCheckPermission(value={"community:knowledge:article:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u6587\u7ae0\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u6587\u7ae0\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u680f\u76ee\u3001\u5206\u7c7b\u7b5b\u9009")
    public R<?> articleList(@RequestParam(required=false) String keyword, @RequestParam(required=false) Long columnId, @RequestParam(required=false) Long classId, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Knowledge] \u5206\u9875\u67e5\u8be2\u77e5\u8bc6\u6587\u7ae0\u5217\u8868, keyword={}, columnId={}, classId={}", new Object[]{keyword, columnId, classId});
        ArticleQueryDTO query = new ArticleQueryDTO();
        query.setKeyword(keyword);
        query.setColumnId(columnId);
        query.setClassId(classId);
        query.setPageNo(pageNo);
        query.setPageSize(pageSize);
        return R.ok((Object)this.communityService.findArticlePage(query));
    }

    @GetMapping(value={"/article/{id}"})
    @SaCheckPermission(value={"community:knowledge:article:query"})
    @Operation(summary="\u83b7\u53d6\u77e5\u8bc6\u6587\u7ae0\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u77e5\u8bc6\u6587\u7ae0\u8be6\u60c5")
    public R<?> articleDetail(@PathVariable Long id) {
        log.info("[Admin-Knowledge] \u83b7\u53d6\u77e5\u8bc6\u6587\u7ae0\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getArticleDetail(id));
    }

    @PostMapping(value={"/article"})
    @SaCheckPermission(value={"community:knowledge:article:add"})
    @Operation(summary="\u521b\u5efa\u77e5\u8bc6\u6587\u7ae0", description="\u521b\u5efa\u65b0\u7684\u77e5\u8bc6\u6587\u7ae0")
    @Log(title="\u77e5\u8bc6\u6587\u7ae0", businessType=BusinessType.INSERT)
    public R<?> createArticle(@Valid @RequestBody ArticleCreateDTO request) {
        log.info("[Admin-Knowledge] \u521b\u5efa\u77e5\u8bc6\u6587\u7ae0, request={}", (Object)request);
        String userId = this.currentUserId();
        String userName = this.currentUserName();
        return R.ok((Object)this.communityService.publishArticle(request, userId, userName, null));
    }

    @PutMapping(value={"/article/{id}"})
    @SaCheckPermission(value={"community:knowledge:article:edit"})
    @Operation(summary="\u66f4\u65b0\u77e5\u8bc6\u6587\u7ae0", description="\u4fee\u6539\u77e5\u8bc6\u6587\u7ae0\u4fe1\u606f")
    @Log(title="\u77e5\u8bc6\u6587\u7ae0", businessType=BusinessType.UPDATE)
    public R<?> updateArticle(@PathVariable Long id, @Valid @RequestBody ArticleCreateDTO request) {
        log.info("[Admin-Knowledge] \u66f4\u65b0\u77e5\u8bc6\u6587\u7ae0, id={}", (Object)id);
        return this.communityService.updateArticle(id, request) ? R.ok() : R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @DeleteMapping(value={"/article/{id}"})
    @SaCheckPermission(value={"community:knowledge:article:remove"})
    @Operation(summary="\u5220\u9664\u77e5\u8bc6\u6587\u7ae0", description="\u5220\u9664\u77e5\u8bc6\u6587\u7ae0")
    @Log(title="\u77e5\u8bc6\u6587\u7ae0", businessType=BusinessType.DELETE)
    public R<?> deleteArticle(@PathVariable Long id) {
        log.info("[Admin-Knowledge] \u5220\u9664\u77e5\u8bc6\u6587\u7ae0, id={}", (Object)id);
        String userId = this.currentUserId();
        return this.communityService.deleteArticle(id, userId) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/article/statistics"})
    @SaCheckPermission(value={"community:knowledge:article:list"})
    @Operation(summary="\u83b7\u53d6\u77e5\u8bc6\u6587\u7ae0\u7edf\u8ba1", description="\u83b7\u53d6\u77e5\u8bc6\u6587\u7ae0\u7edf\u8ba1")
    public R<?> articleStatistics() {
        log.info("[Admin-Knowledge] \u83b7\u53d6\u77e5\u8bc6\u6587\u7ae0\u7edf\u8ba1");
        return R.ok((Object)this.communityService.getArticleStatistics());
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

    @Generated
    public CommunityKnowledgeAdminController(IKnowledgeService knowledgeService, CommunityService communityService) {
        this.knowledgeService = knowledgeService;
        this.communityService = communityService;
    }
}
