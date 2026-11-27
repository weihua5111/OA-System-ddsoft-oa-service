package org.flowengine.answer.api.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.answer.api.vo.PageResultVO;
import org.flowengine.answer.application.dto.QuestionBriefVO;
import org.flowengine.answer.application.dto.QuestionDetailVO;
import org.flowengine.answer.application.dto.QuestionPublishCmd;
import org.flowengine.answer.application.dto.QuestionQuery;
import org.flowengine.answer.application.dto.QuestionUpdateCmd;
import org.flowengine.answer.application.dto.QuestionVO;
import org.flowengine.answer.application.service.AnswerApplicationService;
import org.flowengine.answer.application.service.QuestionApplicationService;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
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
 * 问答问题接口（Task 10，设计书 §4.3）。
 * 20261126-chenweihua：Controller 零业务——只接收→转发→组装；校验/事务/积分全在应用服务。
 * 接口层只依赖 application 服务（ArchUnit R5），不直连 infrastructure。
 *
 * <p>权限口径（控制器裁决）：仅 list/publish 挂 @SaCheckPermission（菜单种子只含
 * answer:question:list / answer:question:publish / answer:answer:publish /
 * answer:admin:list / answer:admin:edit 五个 perms）；其余交互端点靠 Sa-Token 全局登录校验，
 * 加未种子权限会全员 403。delete/close 的 isAdmin 取 LoginHelper.isSuperAdmin()（真实存在，已核实）。
 *
 * <p>路径参数一律 String 接收经 AnswerIds.parse（雪花 ID 超 JS 安全整数）；
 * 新增返回 R&lt;String&gt;——注意 R.ok(String) 重载会把参数放进 msg，必须用双参 ok(msg, data)。
 */
@RestController("answerQuestionController")
@RequestMapping("/answer/question")
@RequiredArgsConstructor
public class QuestionController {

    private final QuestionApplicationService questionApplicationService;
    private final AnswerApplicationService answerApplicationService;

    /** 问题广场分页：tab=latest/hot/bounty/unanswered + 分类/标签/关键词/状态筛选 */
    @SaCheckPermission("answer:question:list")
    @GetMapping("/list")
    public R<PageResultVO<QuestionVO>> list(@RequestParam(defaultValue = "1") Integer pageNum,
                                            @RequestParam(defaultValue = "10") Integer pageSize,
                                            @RequestParam(required = false) String tab,
                                            @RequestParam(required = false) String categoryId,
                                            @RequestParam(required = false) String tagId,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String keyword) {
        QuestionQuery query = new QuestionQuery();
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setTab(tab);
        query.setCategoryId(AnswerIds.parse(categoryId));
        query.setTagId(AnswerIds.parse(tagId));
        query.setStatus(status);
        query.setKeyword(keyword);
        return R.ok(toVO(questionApplicationService.page(query, LoginHelper.getUserId())));
    }

    /** 问题详情（浏览数 +1，当前用户赞/藏标记） */
    @GetMapping("/{id}")
    public R<QuestionDetailVO> detail(@PathVariable String id) {
        return R.ok(questionApplicationService.detail(AnswerIds.parse(id), LoginHelper.getUserId()));
    }

    /** 相似问题推荐（提问防重复，前 5） */
    @GetMapping("/similar")
    public R<List<QuestionBriefVO>> similar(@RequestParam(required = false) String title) {
        return R.ok(questionApplicationService.similar(title));
    }

    /** 发布提问（可选悬赏一并冻结），返回雪花 ID 字符串 */
    @SaCheckPermission("answer:question:publish")
    @PostMapping("/publish")
    public R<String> publish(@RequestBody QuestionPublishCmd cmd) {
        Long id = questionApplicationService.publish(cmd, LoginHelper.getUserId(), LoginHelper.getUsername());
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 编辑问题（仅作者；标题/正文/分类/标签） */
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable String id, @RequestBody QuestionUpdateCmd cmd) {
        questionApplicationService.update(AnswerIds.parse(id), cmd, LoginHelper.getUserId());
        return R.ok();
    }

    /** 删除问题（软删，作者或超管；七表级联） */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        questionApplicationService.delete(AnswerIds.parse(id), LoginHelper.getUserId(), LoginHelper.isSuperAdmin());
        return R.ok();
    }

    /** 点赞（幂等，不计积分） */
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable String id) {
        questionApplicationService.like(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 取消点赞（幂等） */
    @DeleteMapping("/{id}/like")
    public R<Void> unlike(@PathVariable String id) {
        questionApplicationService.unlike(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 收藏（幂等，不计积分） */
    @PostMapping("/{id}/collect")
    public R<Void> collect(@PathVariable String id) {
        questionApplicationService.collect(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 取消收藏（幂等） */
    @DeleteMapping("/{id}/collect")
    public R<Void> uncollect(@PathVariable String id) {
        questionApplicationService.uncollect(AnswerIds.parse(id), LoginHelper.getUserId());
        return R.ok();
    }

    /** 关闭问题（作者或超管；active 悬赏幂等退还） */
    @PostMapping("/{id}/close")
    public R<Void> close(@PathVariable String id) {
        questionApplicationService.close(AnswerIds.parse(id), LoginHelper.getUserId(), LoginHelper.isSuperAdmin());
        return R.ok();
    }

    /**
     * 我的分页：type=question 我的提问 / answer 我的回答 / collect 我的收藏。
     * 三态出参行类型不同（QuestionVO/AnswerVO），外壳统一 PageResultVO。
     */
    @GetMapping("/my")
    public R<PageResultVO<?>> my(@RequestParam(defaultValue = "question") String type,
                                 @RequestParam(defaultValue = "1") Integer pageNum,
                                 @RequestParam(defaultValue = "10") Integer pageSize) {
        Long userId = LoginHelper.getUserId();
        return switch (type) {
            case "question" -> R.ok(toVO(questionApplicationService.myQuestions(userId, pageNum, pageSize)));
            case "answer" -> R.ok(toVO(answerApplicationService.myAnswers(userId, pageNum, pageSize)));
            case "collect" -> R.ok(toVO(questionApplicationService.myCollects(userId, pageNum, pageSize)));
            default -> throw new ServiceException("type 参数不正确");
        };
    }

    private static <T> PageResultVO<T> toVO(PageResult<T> p) {
        return PageResultVO.of(p.getRows(), p.getTotal(), p.getPageNum(), p.getPageSize());
    }
}
