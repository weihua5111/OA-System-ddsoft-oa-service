package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.application.service.FlowTemplateApplicationService;
import org.flowengine.reservation.domain.entity.FeRsvFlowStep;
import org.flowengine.reservation.domain.entity.FeRsvFlowTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 流程模板接口。
 * 20261007-chenweihua：路径挂 /reservation/flow-template/**，权限码
 * reservation:config:flow:{list|add|edit|remove}。
 * 模板与步骤作为一次保存提交（POST body 里 template + steps 同体），
 * 由 FlowTemplateApplicationService 在单事务内全量替换步骤。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/flow-template")
@RequiredArgsConstructor
public class FlowTemplateController {

    private final FlowTemplateApplicationService service;

    /** 模板分页列表 */
    @SaCheckPermission("reservation:config:flow:list")
    @GetMapping("/page")
    public R<PageResultVO<FeRsvFlowTemplate>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                                   @RequestParam(defaultValue = "20") Integer pageSize,
                                                   @RequestParam(required = false) String status,
                                                   @RequestParam(required = false) String keyword) {
        return R.ok(service.page(pageNum, pageSize, status, keyword));
    }

    /** 模板详情 */
    @SaCheckPermission("reservation:config:flow:list")
    @GetMapping("/{id}")
    public R<FeRsvFlowTemplate> detail(@PathVariable String id) {
        return R.ok(service.detail(parseId(id)));
    }

    /** 模板下的步骤列表 */
    @SaCheckPermission("reservation:config:flow:list")
    @GetMapping("/{id}/steps")
    public R<List<FeRsvFlowStep>> steps(@PathVariable String id) {
        return R.ok(service.steps(parseId(id)));
    }

    /** 保存模板（新增或更新），template + steps 同体提交，步骤全量替换 */
    @SaCheckPermission("reservation:config:flow:edit")
    @PostMapping("/save")
    public R<String> save(@RequestBody FlowTemplateSaveRequest request) {
        if (request == null || request.getTemplate() == null) {
            throw new ServiceException("模板不能为空");
        }
        return R.ok(String.valueOf(
                service.save(request.getTemplate(), request.getSteps())));
    }

    /** 删除模板（逻辑删模板 + 级联物理删步骤） */
    @SaCheckPermission("reservation:config:flow:remove")
    @PostMapping("/remove")
    public R<Void> remove(@RequestBody FeRsvFlowTemplate body) {
        if (body == null || body.getId() == null) {
            throw new ServiceException("模板主键不能为空");
        }
        service.delete(body.getId());
        return R.ok();
    }

    /** 保存请求体：模板 + 步骤组 */
    @Data
    public static class FlowTemplateSaveRequest {
        private FeRsvFlowTemplate template;
        private List<FeRsvFlowStep> steps;
    }

    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("ID 格式错误：" + raw);
        }
    }
}