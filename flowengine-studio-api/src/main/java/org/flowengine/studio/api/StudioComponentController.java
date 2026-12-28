package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioComponentApplicationService;
import org.flowengine.studio.application.StudioComponentSetApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.model.entity.StudioComponent;
import org.flowengine.studio.domain.model.entity.StudioComponentSet;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 组件与组件集 REST 接口
 * <p>
 * 组件集与组件共用 /studio/component 前缀，因为二者是同一个界面概念的两半
 * （组件集提供变体轴，组件是轴上的成员），拆成两个前缀会让前端组件面板需要拼两个 baseURL。
 * 各自仍由独立的 Application Service 编排 —— 组件集与组件的写入路径与校验规则完全不同，
 * 合成一个服务会让「改组件集」意外带上组件字段的校验。
 *
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/component")
@SaCheckLogin
public class StudioComponentController {

    private final StudioComponentApplicationService studioComponentService;
    private final StudioComponentSetApplicationService studioComponentSetService;
    private final StudioWriteActionPort studioWriteActionPort;

    // ===================== 组件 =====================

    /** 查询某项目的组件列表（含变体取值，供组件面板按组件集分组展示） */
    @GetMapping("/list/{projectId}")
    public R<List<StudioComponent>> list(@PathVariable String projectId) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioComponent] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioComponentService.selectListByProject(longId));
    }

    /** 创建主组件（返回字符串 ID，避免前端 JSON Number 精度丢失） */
    @PostMapping
    public R<String> add(@RequestBody StudioComponent entity) {
        // 20261227-chenweihua：创建组件统一委派 Action Gateway（studio.component.create）。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId", StudioRestActionSupport.text(entity.getProjectId()));
        StudioRestActionSupport.putIfNotNull(args, "componentName", entity.getComponentName());
        StudioRestActionSupport.putIfNotNull(args, "mainNodeId", entity.getMainNodeId());
        StudioRestActionSupport.putIfNotNull(args, "description", entity.getDescription());
        StudioRestActionSupport.putIfNotNull(args, "variantValues", entity.getVariantValues());
        StudioRestActionSupport.putIfNotNull(args, "propDefs", entity.getPropDefs());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.component.create", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        String componentId = StudioRestActionSupport.text(StudioRestActionSupport.result(outcome), "componentId");
        return R.ok("操作成功", componentId);
    }

    /** 更新组件定义 */
    @PutMapping
    public R<Void> edit(@RequestBody StudioComponent entity) {
        // 20261227-chenweihua：更新组件统一委派 Action Gateway（studio.component.update）。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "componentId", StudioRestActionSupport.text(entity.getId()));
        StudioRestActionSupport.putIfNotNull(args, "componentName", entity.getComponentName());
        StudioRestActionSupport.putIfNotNull(args, "mainNodeId", entity.getMainNodeId());
        StudioRestActionSupport.putIfNotNull(args, "description", entity.getDescription());
        StudioRestActionSupport.putIfNotNull(args, "variantValues", entity.getVariantValues());
        StudioRestActionSupport.putIfNotNull(args, "propDefs", entity.getPropDefs());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.component.update", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }

    /** 批量删除组件（逗号分隔的 ID 字符串） */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioComponent] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的组件");
        }
        // 20261227-chenweihua：删除组件统一委派 Action Gateway（studio.component.delete）。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.component.delete",
                Map.of("ids", StudioRestActionSupport.stringList(idList)),
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }

    // ===================== 组件集（变体矩阵） =====================

    /** 创建组件集 */
    @PostMapping("/set")
    public R<String> addSet(@RequestBody StudioComponentSet entity) {
        Long id = studioComponentSetService.insert(entity);
        // 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 更新组件集 */
    @PutMapping("/set")
    public R<Void> editSet(@RequestBody StudioComponentSet entity) {
        studioComponentSetService.update(entity);
        return R.ok();
    }

    /**
     * 某项目的组件集列表（变体轴定义）。
     * 文档 08 §7.4.1 G1：组件面板要轴顺序与取值全集，不能只靠成员反推。
     */
    @GetMapping("/set/list/{projectId}")
    public R<List<StudioComponentSet>> listSets(@PathVariable String projectId) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioComponent] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioComponentSetService.selectListByProject(longId));
    }

    /** 批量删除组件集（逗号分隔 ID） */
    @DeleteMapping("/set/{ids}")
    public R<Void> removeSets(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioComponent] 批量删除组件集时ID列表为空: {}", ids);
            return R.fail("请选择要删除的组件集");
        }
        studioComponentSetService.deleteByIds(idList);
        return R.ok();
    }
}
