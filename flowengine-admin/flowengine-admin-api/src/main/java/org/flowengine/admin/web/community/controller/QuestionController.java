package org.flowengine.admin.web.community.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.service.IQuestionService;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.application.community.vo.QuestionVO;
import org.springframework.web.bind.annotation.*;

/**
 * 问答问题管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("feQuestionController")
@RequestMapping("/fe/community/question")
@RequiredArgsConstructor
@Tag(name = "问答问题管理", description = "问答问题管理相关接口")
public class QuestionController {

    private final IQuestionService questionService;

    @Operation(summary = "问题分页列表")
    @SaCheckLogin
    @PostMapping("/list")
    public R<IPage<QuestionVO>> listPage(@RequestBody QuestionQueryDTO dto) {
        Long userId = LoginHelper.getUserId();
        return R.ok(questionService.listPage(dto, userId));
    }

    @Operation(summary = "获取问题详情")
    @SaCheckLogin
    @GetMapping("/{id}")
    public R<QuestionVO> getDetail(@PathVariable Long id) {
        Long userId = LoginHelper.getUserId();
        return R.ok(questionService.getDetail(id, userId));
    }

    @Operation(summary = "提问")
    @SaCheckLogin
    @PostMapping
    public R<Long> ask(@Valid @RequestBody QuestionCreateDTO dto) {
        return R.ok(questionService.ask(dto));
    }

    @Operation(summary = "更新问题")
    @SaCheckLogin
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody QuestionUpdateDTO dto) {
        return toAjax(questionService.update(id, dto));
    }

    @Operation(summary = "删除问题")
    @SaCheckLogin
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(questionService.delete(id));
    }

    @Operation(summary = "回答问题")
    @SaCheckLogin
    @PostMapping("/{id}/answer")
    public R<Long> answer(@PathVariable Long id, @Valid @RequestBody AnswerCreateDTO dto) {
        return R.ok(questionService.answer(id, dto));
    }

    @Operation(summary = "获取回答列表")
    @SaCheckLogin
    @GetMapping("/{id}/answers")
    public R<IPage<AnswerVO>> getAnswerList(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(questionService.getAnswerList(id, pageNo, pageSize));
    }

    @Operation(summary = "采纳答案")
    @SaCheckLogin
    @PostMapping("/{id}/accept/{answerId}")
    public R<Void> acceptAnswer(
            @PathVariable Long id,
            @PathVariable Long answerId) {
        return toAjax(questionService.acceptAnswer(id, answerId));
    }

    @Operation(summary = "点赞问题")
    @SaCheckLogin
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable Long id) {
        return toAjax(questionService.like(id));
    }

    @Operation(summary = "取消点赞问题")
    @SaCheckLogin
    @DeleteMapping("/{id}/like")
    public R<Void> unlike(@PathVariable Long id) {
        return toAjax(questionService.unlike(id));
    }

    @Operation(summary = "收藏问题")
    @SaCheckLogin
    @PostMapping("/{id}/collect")
    public R<Void> collect(@PathVariable Long id) {
        return toAjax(questionService.collect(id));
    }

    @Operation(summary = "取消收藏问题")
    @SaCheckLogin
    @DeleteMapping("/{id}/collect")
    public R<Void> uncollect(@PathVariable Long id) {
        return toAjax(questionService.uncollect(id));
    }

    @Operation(summary = "我的提问")
    @SaCheckLogin
    @GetMapping("/my")
    public R<IPage<QuestionVO>> getMyQuestions(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        QuestionQueryDTO dto = new QuestionQueryDTO();
        dto.setKeyword(keyword);
        dto.setCategory(category);
        dto.setStatus(status);
        dto.setPageNo(pageNo);
        dto.setPageSize(pageSize);
        return R.ok(questionService.getMyQuestions(dto));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
