package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.FormFieldAttriLinkApplicationService;
import org.flowengine.workflow.application.step.dto.FormFieldAttriLinkDTO;
import org.flowengine.workflow.application.step.dto.FormFieldAttriLinkSaveRequest;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 表单字段属性链接Controller
 * API前缀: /workflow/definition/form/field/link
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequestMapping("/workflow/definition/form/field/link")
@RequiredArgsConstructor
@Tag(name = "表单字段属性链接", description = "表单字段属性链接配置相关接口")
public class FormFieldAttriLinkController {

    private final FormFieldAttriLinkApplicationService formFieldAttriLinkApplicationService;

    /**
     * 获取表单字段属性链接配置
     */
    @GetMapping("/{definitionId}")
    @Operation(summary = "获取表单字段属性链接配置", description = "根据流程定义ID获取表单字段属性链接配置列表")
    @SaCheckPermission("workflow:form:query")
    public R<List<FormFieldAttriLinkDTO>> getFormFieldAttriLinkList(
            @Parameter(description = "流程定义ID", required = true) @PathVariable String definitionId) {
        log.info("获取表单字段属性链接配置: definitionId={}", definitionId);
        return R.ok(formFieldAttriLinkApplicationService.getFormFieldAttriLinkList(definitionId));
    }

    /**
     * 保存表单字段属性链接配置
     */
    @PostMapping("/")
    @Operation(summary = "保存表单字段属性链接配置", description = "保存或更新表单字段属性链接配置")
    @SaCheckPermission("workflow:form:edit")
    public R<Void> saveFormFieldAttriLink(@Validated @RequestBody FormFieldAttriLinkSaveRequest request) {
        log.info("保存表单字段属性链接配置: definitionId={}", request.getDefinitionId());
        Long userId = LoginHelper.getUserId();
        formFieldAttriLinkApplicationService.saveFormFieldAttriLink(request, userId);
        return R.ok();
    }
}
