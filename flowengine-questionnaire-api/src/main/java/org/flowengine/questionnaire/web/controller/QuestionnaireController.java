package org.flowengine.questionnaire.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.result.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.questionnaire.application.dto.*;
import org.flowengine.questionnaire.application.service.QuestionnaireApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 问卷 Controller
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Tag(name = "问卷管理", description = "问卷调查管理接口")
@RestController
@RequestMapping("/questionnaire")
@RequiredArgsConstructor
public class QuestionnaireController {

    private final QuestionnaireApplicationService applicationService;

    @Operation(summary = "创建问卷", description = "创建新的问卷（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PostMapping("/create")
    public R<QuestionnaireDetailVO> create(@Validated @RequestBody QuestionnaireRequestDTO request) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可创建问卷");
        }
        return applicationService.create(request);
    }

    @Operation(summary = "更新问卷", description = "更新问卷信息（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PutMapping("/update")
    public R<QuestionnaireDetailVO> update(@Validated @RequestBody QuestionnaireRequestDTO request) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可更新问卷");
        }
        return applicationService.update(request);
    }

    @Operation(summary = "删除问卷", description = "删除问卷（逻辑删除，管理员）")
    @SaCheckPermission("questionnaire:manage")
    @DeleteMapping("/delete/{id}")
    public R<Void> delete(@PathVariable @Parameter(description = "问卷ID") String id) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可删除问卷");
        }
        return applicationService.delete(id);
    }

    @Operation(summary = "获取问卷详情", description = "获取问卷详情（含题目）")
    @GetMapping("/detail/{id}")
    public R<QuestionnaireDetailVO> getDetail(@PathVariable @Parameter(description = "问卷ID") String id) {
        return applicationService.getDetail(id);
    }

    @Operation(summary = "分页查询问卷", description = "分页查询问卷列表")
    @GetMapping("/page")
    public R<java.util.List<QuestionnaireDetailVO>> queryPage(@Validated QuestionnaireQueryDTO query) {
        return applicationService.queryPage(query);
    }

    @Operation(summary = "发布问卷", description = "将问卷从草稿状态发布（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PostMapping("/publish/{id}")
    public R<Void> publish(@PathVariable @Parameter(description = "问卷ID") String id) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可发布问卷");
        }
        return applicationService.publish(id);
    }

    @Operation(summary = "关闭问卷", description = "关闭已发布的问卷（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PostMapping("/close/{id}")
    public R<Void> close(@PathVariable @Parameter(description = "问卷ID") String id) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可关闭问卷");
        }
        return applicationService.close(id);
    }

    @Operation(summary = "添加题目", description = "向问卷添加题目（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PostMapping("/{questionnaireId}/question")
    public R<QuestionVO> addQuestion(
            @PathVariable @Parameter(description = "问卷ID") String questionnaireId,
            @Validated @RequestBody QuestionRequestDTO request) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可维护题目");
        }
        return applicationService.addQuestion(questionnaireId, request);
    }

    @Operation(summary = "更新题目", description = "更新问卷题目（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PutMapping("/{questionnaireId}/question")
    public R<QuestionVO> updateQuestion(
            @PathVariable @Parameter(description = "问卷ID") String questionnaireId,
            @Validated @RequestBody QuestionRequestDTO request) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可维护题目");
        }
        return applicationService.updateQuestion(questionnaireId, request);
    }

    @Operation(summary = "删除题目", description = "删除问卷题目（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @DeleteMapping("/{questionnaireId}/question/{questionId}")
    public R<Void> deleteQuestion(
            @PathVariable @Parameter(description = "问卷ID") String questionnaireId,
            @PathVariable @Parameter(description = "题目ID") String questionId) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可维护题目");
        }
        return applicationService.deleteQuestion(questionnaireId, questionId);
    }

    @Operation(summary = "获取问卷统计", description = "获取问卷填写统计数据（管理员）")
    @GetMapping("/statistics/{questionnaireId}")
    public R<QuestionnaireStatisticsVO> getStatistics(
            @PathVariable @Parameter(description = "问卷ID") String questionnaireId) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可查看问卷统计");
        }
        return applicationService.getStatistics(questionnaireId);
    }

    @Operation(summary = "提交问卷响应", description = "用户提交问卷填写内容")
    @PostMapping("/response")
    public R<Void> submitResponse(@Validated @RequestBody ResponseSubmitRequestDTO request) {
        return applicationService.submitResponse(request);
    }

    @Operation(summary = "导出问卷数据", description = "导出问卷填写数据为Excel（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @GetMapping("/export/{questionnaireId}")
    public R<byte[]> exportExcel(
            @PathVariable @Parameter(description = "问卷ID") String questionnaireId) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可导出问卷数据");
        }
        return applicationService.exportExcel(questionnaireId);
    }

    @Operation(summary = "设置置顶", description = "设置或取消问卷置顶（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PostMapping("/top/{id}")
    public R<Void> setTop(
            @PathVariable @Parameter(description = "问卷ID") String id,
            @RequestParam @Parameter(description = "是否置顶") Boolean topFlag) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可设置置顶");
        }
        return applicationService.setTop(id, topFlag);
    }

    @Operation(summary = "设置加精", description = "设置或取消问卷加精（管理员）")
    @SaCheckPermission("questionnaire:manage")
    @PostMapping("/elite/{id}")
    public R<Void> setElite(
            @PathVariable @Parameter(description = "问卷ID") String id,
            @RequestParam @Parameter(description = "是否加精") Boolean eliteFlag) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可设置加精");
        }
        return applicationService.setElite(id, eliteFlag);
    }
}
