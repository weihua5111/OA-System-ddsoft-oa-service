package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fasterxml.jackson.core.JsonProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.service.IQuestionnaireService;
import org.flowengine.admin.application.community.vo.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 问卷调查控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feQuestionnaireController")
@RequiredArgsConstructor
@RequestMapping("/fe/community/questionnaire")
@Tag(name = "问卷调查管理", description = "问卷调查管理相关接口")
public class QuestionnaireController {

    private final IQuestionnaireService questionnaireService;

    // ==================== 查询接口 ====================

    @Operation(summary = "问卷分页列表")
    @SaCheckLogin
    @PostMapping("/list")
    public R<IPage<QuestionnaireVO>> list(@RequestBody QuestionnaireQueryDTO dto) {
        return R.ok(questionnaireService.listPage(dto));
    }

    @Operation(summary = "问卷详情")
    @SaCheckLogin
    @GetMapping("/{id}")
    public R<QuestionnaireDetailVO> getDetail(@PathVariable("id") Long id) {
        return R.ok(questionnaireService.getDetail(id));
    }

    @Operation(summary = "获取题目列表")
    @SaCheckLogin
    @GetMapping("/{id}/questions")
    public R<List<QuestionVO>> getQuestions(@PathVariable("id") Long id) {
        return R.ok(questionnaireService.getQuestions(id));
    }

    @Operation(summary = "问卷统计")
    @SaCheckLogin
    @GetMapping("/{id}/statistics")
    public R<QuestionnaireStatisticsVO> getStatistics(@PathVariable("id") Long id) throws JsonProcessingException {
        return R.ok(questionnaireService.getStatistics(id));
    }

    @Operation(summary = "我的问卷")
    @SaCheckLogin
    @GetMapping("/my")
    public R<IPage<QuestionnaireVO>> getMyQuestionnaires(@Valid QuestionnaireQueryDTO dto) {
        return R.ok(questionnaireService.getMyQuestionnaires(dto));
    }

    // ==================== 创建/更新接口 ====================

    @Operation(summary = "创建问卷")
    @SaCheckLogin
    @PostMapping
    public R<Long> create(@Valid @RequestBody QuestionnaireCreateDTO dto) {
        return R.ok(questionnaireService.create(dto));
    }

    @Operation(summary = "更新问卷")
    @SaCheckLogin
    @PutMapping("/{id}")
    public R<Boolean> update(@PathVariable("id") Long id, @Valid @RequestBody QuestionnaireUpdateDTO dto) {
        return R.ok(questionnaireService.update(id, dto));
    }

    @Operation(summary = "删除问卷")
    @SaCheckLogin
    @DeleteMapping("/{id}")
    public R<Boolean> delete(@PathVariable("id") Long id) {
        return R.ok(questionnaireService.delete(id));
    }

    // ==================== 状态操作接口 ====================

    @Operation(summary = "发布问卷")
    @SaCheckLogin
    @PostMapping("/{id}/publish")
    public R<Boolean> publish(@PathVariable("id") Long id) {
        return R.ok(questionnaireService.publish(id));
    }

    @Operation(summary = "关闭问卷")
    @SaCheckLogin
    @PostMapping("/{id}/close")
    public R<Boolean> close(@PathVariable("id") Long id) {
        return R.ok(questionnaireService.close(id));
    }

    // ==================== 题目管理接口 ====================

    @Operation(summary = "添加题目")
    @SaCheckLogin
    @PostMapping("/{id}/question")
    public R<Long> addQuestion(@PathVariable("id") Long questionnaireId, @Valid @RequestBody QuestionDTO dto) {
        return R.ok(questionnaireService.addQuestion(questionnaireId, dto));
    }

    @Operation(summary = "更新题目")
    @SaCheckLogin
    @PutMapping("/{id}/question/{questionId}")
    public R<Boolean> updateQuestion(
            @PathVariable("id") Long questionnaireId,
            @PathVariable("questionId") Long questionId,
            @Valid @RequestBody QuestionDTO dto) {
        return R.ok(questionnaireService.updateQuestion(questionnaireId, questionId, dto));
    }

    @Operation(summary = "删除题目")
    @SaCheckLogin
    @DeleteMapping("/{id}/question/{questionId}")
    public R<Boolean> deleteQuestion(
            @PathVariable("id") Long questionnaireId,
            @PathVariable("questionId") Long questionId) {
        return R.ok(questionnaireService.deleteQuestion(questionnaireId, questionId));
    }

    // ==================== 导出接口 ====================

    @Operation(summary = "导出问卷结果")
    @SaCheckLogin
    @GetMapping("/{id}/export")
    public R<String> export(@PathVariable("id") Long id) throws JsonProcessingException {
        QuestionnaireStatisticsVO statistics = questionnaireService.getStatistics(id);
        return R.ok("导出功能需要根据业务实现，当前返回统计数据：" + statistics.getTitle(), "导出功能需要根据业务实现，当前返回统计数据：" + statistics.getTitle());
    }
}
