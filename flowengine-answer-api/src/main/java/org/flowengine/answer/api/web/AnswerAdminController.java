package org.flowengine.answer.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.answer.api.vo.PageResultVO;
import org.flowengine.answer.application.dto.CategoryCmd;
import org.flowengine.answer.application.dto.CategoryVO;
import org.flowengine.answer.application.dto.QuestionQuery;
import org.flowengine.answer.application.dto.QuestionVO;
import org.flowengine.answer.application.dto.TagVO;
import org.flowengine.answer.application.service.AnswerAdminApplicationService;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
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
 * 问答管理端接口（Task 10，设计书 §4.3）。
 * 20261126-chenweihua：Controller 零业务——只接收→转发→组装；删除保护/委托 isAdmin=true 全在应用服务。
 * 接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 *
 * <p>权限口径（控制器裁决）：读端点一律 @SaCheckPermission("answer:admin:list")、
 * 写端点一律 "answer:admin:edit"（两个 perms 均已菜单种子）。
 * 问题关闭/删除经 AnswerAdminApplicationService 委托提问服务 isAdmin=true，权限注解已拦非管理员。
 */
@RestController("answerAdminController")
@RequestMapping("/answer/admin")
@RequiredArgsConstructor
public class AnswerAdminController {

    private final AnswerAdminApplicationService answerAdminApplicationService;

    // ==================== 分类 CRUD ====================

    /** 分类列表（含停用，sort 升序） */
    @SaCheckPermission("answer:admin:list")
    @GetMapping("/category/list")
    public R<List<CategoryVO>> listCategories() {
        return R.ok(answerAdminApplicationService.listCategories());
    }

    /** 新增分类（name 非空≤50 重名抛），返回雪花 ID 字符串 */
    @SaCheckPermission("answer:admin:edit")
    @PostMapping("/category")
    public R<String> createCategory(@RequestBody CategoryCmd cmd) {
        Long id = answerAdminApplicationService.createCategory(cmd, LoginHelper.getUserId());
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 编辑分类（name/sort/status） */
    @SaCheckPermission("answer:admin:edit")
    @PutMapping("/category/{id}")
    public R<Void> updateCategory(@PathVariable String id, @RequestBody CategoryCmd cmd) {
        answerAdminApplicationService.updateCategory(AnswerIds.parse(id), cmd, LoginHelper.getUserId());
        return R.ok();
    }

    /** 删除分类（分类下存在问题禁删） */
    @SaCheckPermission("answer:admin:edit")
    @DeleteMapping("/category/{id}")
    public R<Void> deleteCategory(@PathVariable String id) {
        answerAdminApplicationService.deleteCategory(AnswerIds.parse(id));
        return R.ok();
    }

    // ==================== 标签管理 ====================

    /** 标签分页（keyword 按名模糊） */
    @SaCheckPermission("answer:admin:list")
    @GetMapping("/tag/page")
    public R<PageResultVO<TagVO>> pageTags(@RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") Integer pageNum,
                                           @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<TagVO> p = answerAdminApplicationService.pageTags(keyword, pageNum, pageSize);
        return R.ok(PageResultVO.of(p.getRows(), p.getTotal(), p.getPageNum(), p.getPageSize()));
    }

    /** 删除标签（软删，question_tag 关联保留） */
    @SaCheckPermission("answer:admin:edit")
    @DeleteMapping("/tag/{id}")
    public R<Void> deleteTag(@PathVariable String id) {
        answerAdminApplicationService.deleteTag(AnswerIds.parse(id));
        return R.ok();
    }

    // ==================== 问题治理 ====================

    /** 问题管理分页（复用广场分页管线；status=open/resolved/closed 服务端真过滤） */
    @SaCheckPermission("answer:admin:list")
    @GetMapping("/question/page")
    public R<PageResultVO<QuestionVO>> pageQuestions(@RequestParam(defaultValue = "1") Integer pageNum,
                                                     @RequestParam(defaultValue = "10") Integer pageSize,
                                                     @RequestParam(required = false) String tab,
                                                     @RequestParam(required = false) String categoryId,
                                                     @RequestParam(required = false) String tagId,
                                                     @RequestParam(required = false) String keyword,
                                                     @RequestParam(required = false) String status) {
        QuestionQuery query = new QuestionQuery();
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setTab(tab);
        query.setCategoryId(AnswerIds.parse(categoryId));
        query.setTagId(AnswerIds.parse(tagId));
        query.setKeyword(keyword);
        query.setStatus(status);
        PageResult<QuestionVO> p = answerAdminApplicationService.pageQuestions(query, LoginHelper.getUserId());
        return R.ok(PageResultVO.of(p.getRows(), p.getTotal(), p.getPageNum(), p.getPageSize()));
    }

    /** 置顶/取消置顶 */
    @SaCheckPermission("answer:admin:edit")
    @PostMapping("/question/{id}/top")
    public R<Void> markTop(@PathVariable String id, @RequestParam boolean isTop) {
        answerAdminApplicationService.markTop(AnswerIds.parse(id), isTop);
        return R.ok();
    }

    /** 管理员关闭问题（active 悬赏幂等退还） */
    @SaCheckPermission("answer:admin:edit")
    @PostMapping("/question/{id}/close")
    public R<Void> closeQuestion(@PathVariable String id) {
        answerAdminApplicationService.closeQuestion(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 管理员删除问题（七表级联软删） */
    @SaCheckPermission("answer:admin:edit")
    @DeleteMapping("/question/{id}")
    public R<Void> deleteQuestion(@PathVariable String id) {
        answerAdminApplicationService.deleteQuestion(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }
}
