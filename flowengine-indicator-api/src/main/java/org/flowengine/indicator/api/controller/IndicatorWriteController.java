package org.flowengine.indicator.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.indicator.api.dto.CaliberSaveRequest;
import org.flowengine.indicator.api.dto.HintRequest;
import org.flowengine.indicator.api.dto.IdRequest;
import org.flowengine.indicator.api.dto.IndicatorCreateRequest;
import org.flowengine.indicator.api.dto.IndicatorUpdateRequest;
import org.flowengine.indicator.api.dto.RelationSaveRequest;
import org.flowengine.indicator.api.dto.TargetRequest;
import org.flowengine.indicator.application.service.IndicatorWriteService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 20261115-chenweihua
 * 指标域写接口（B4，契约 indicatorCreate/indicatorUpdate/indicatorDelete/indicatorToggle/
 * hintSave/targetSave/caliberSave/relationSave，8 端点）。
 * Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 §5.1）；
 * 路径带 id 的一律以路径 id 为准，请求体 id 仅兼容前端契约形状。
 * 业务失败由 IndicatorExceptionAdvice 转真实 HTTP 4xx＋中文 msg。
 */
@Slf4j
@RestController("indicatorIndicatorWriteController")
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "指标监测-指标写", description = "指标写操作：新建、更新、删除、启停、手工提示语、目标值与月度计划、口径与关系维护")
public class IndicatorWriteController {

    private final IndicatorWriteService indicatorWriteService;

    /** 新建指标（编码唯一，target>0，必填 name/code/unit/kind） */
    @SaCheckPermission("indicator:indicator:add")
    @PostMapping("/indicators")
    @Operation(summary = "新建指标（编码唯一，target>0）")
    public R<Map<String, Object>> create(@RequestBody IndicatorCreateRequest body) {
        return R.ok(indicatorWriteService.create(body != null ? body.data() : null));
    }

    /** 更新指标（只应用补丁非 null 字段） */
    @SaCheckPermission("indicator:indicator:edit")
    @PutMapping("/indicators/{id}")
    @Operation(summary = "更新指标（只应用补丁非 null 字段）")
    public R<Map<String, Object>> update(@PathVariable String id, @RequestBody IndicatorUpdateRequest body) {
        return R.ok(indicatorWriteService.update(id, body != null ? body.data() : null));
    }

    /** 删除指标（被规则/场景引用时 409；请求体可缺省，以路径 id 为准） */
    @SaCheckPermission("indicator:indicator:remove")
    @DeleteMapping("/indicators/{id}")
    @Operation(summary = "删除指标（被引用时 409，以路径 id 为准）")
    public R<Map<String, Object>> delete(@PathVariable String id,
                                         @RequestBody(required = false) IdRequest body) {
        return R.ok(indicatorWriteService.delete(id));
    }

    /** 启用/停用切换 */
    @SaCheckPermission("indicator:indicator:edit")
    @PutMapping("/indicators/{id}/status")
    @Operation(summary = "指标启用/停用切换")
    public R<Map<String, Object>> toggleStatus(@PathVariable String id,
                                               @RequestBody(required = false) IdRequest body) {
        return R.ok(indicatorWriteService.toggleStatus(id));
    }

    /** 保存业务部门手工提示语 */
    @SaCheckPermission("indicator:indicator:edit")
    @PutMapping("/indicators/{id}/hint")
    @Operation(summary = "保存业务部门手工提示语")
    public R<Map<String, Object>> saveHint(@PathVariable String id, @RequestBody HintRequest body) {
        return R.ok(indicatorWriteService.saveHint(id, body != null ? body.text() : null));
    }

    /** 保存目标值与月度计划（target>0；plan 若给必须 12 项） */
    @SaCheckPermission("indicator:indicator:edit")
    @PutMapping("/targets/{id}")
    @Operation(summary = "保存目标值与月度计划（plan 若给必须 12 项）")
    public R<Map<String, Object>> saveTarget(@PathVariable String id, @RequestBody TargetRequest body) {
        return R.ok(indicatorWriteService.saveTarget(id,
            body != null ? body.target() : null, body != null ? body.plan() : null));
    }

    /** 保存口径（同名更新，追加版本记录） */
    @SaCheckPermission("indicator:caliber:save")
    @PostMapping("/indicators/{id}/calibers")
    @Operation(summary = "保存口径（同名更新，追加版本记录）")
    public R<Map<String, Object>> saveCaliber(@PathVariable String id, @RequestBody CaliberSaveRequest body) {
        return R.ok(indicatorWriteService.saveCaliber(id, body != null ? body.caliber() : null));
    }

    /** 保存/删除指标关系（remove=true 删除） */
    @SaCheckPermission("indicator:relation:save")
    @PostMapping("/indicators/{id}/relations")
    @Operation(summary = "保存/删除指标关系（remove=true 删除）")
    public R<Map<String, Object>> saveRelation(@PathVariable String id, @RequestBody RelationSaveRequest body) {
        return R.ok(indicatorWriteService.saveRelation(id,
            body != null ? body.relation() : null, body != null ? body.remove() : null));
    }
}