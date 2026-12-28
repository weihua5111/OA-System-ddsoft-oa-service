package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioTokenCollectionApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 变量集合（Design Token）REST 接口
 * <p>
 * 路径用 /studio/token 而不是 /studio/tokenCollection ——
 * 前端与设计稿里都统一称其为「变量」，接口路径跟随界面用语，避免两套叫法。
 *
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/token")
@SaCheckLogin
public class StudioTokenCollectionController {

    private final StudioTokenCollectionApplicationService studioTokenCollectionService;
    private final StudioWriteActionPort studioWriteActionPort;

    /** 查询某项目的变量集合列表 */
    @GetMapping("/list/{projectId}")
    public R<List<StudioTokenCollection>> list(@PathVariable String projectId) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioTokenCollection] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioTokenCollectionService.selectListByProject(longId));
    }

    /** 创建变量集合（返回字符串 ID，避免前端 JSON Number 精度丢失） */
    @PostMapping
    public R<String> add(@RequestBody StudioTokenCollection entity) {
        // 20261227-chenweihua：创建变量集合统一委派 Action Gateway（studio.token.collection.create），
        // 与 AI 原生路径共用同一 Policy / 幂等 / HITL / Outbox / 审计链。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId", StudioRestActionSupport.text(entity.getProjectId()));
        StudioRestActionSupport.putIfNotNull(args, "collectionName", entity.getCollectionName());
        StudioRestActionSupport.putIfNotNull(args, "modes", entity.getModes());
        StudioRestActionSupport.putIfNotNull(args, "tokens", entity.getTokens());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.token.collection.create", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok("操作成功",
                StudioRestActionSupport.text(StudioRestActionSupport.result(outcome), "collectionId"));
    }

    /** 更新变量集合（含 tokens） */
    @PutMapping
    public R<Void> edit(@RequestBody StudioTokenCollection entity) {
        // 20261227-chenweihua：更新变量集合统一委派 Action Gateway（studio.token.collection.update）。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "collectionId", StudioRestActionSupport.text(entity.getId()));
        StudioRestActionSupport.putIfNotNull(args, "collectionName", entity.getCollectionName());
        StudioRestActionSupport.putIfNotNull(args, "modes", entity.getModes());
        StudioRestActionSupport.putIfNotNull(args, "tokens", entity.getTokens());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.token.collection.update", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }

    /**
     * 批量删除变量集合。内置只读集合由应用层拒绝删除。
     * 文档 08 §7.4.1 G4。
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioTokenCollection] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的变量集合");
        }
        // 20261227-chenweihua：删除变量集合统一委派 Action Gateway（studio.token.collection.delete）。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.token.collection.delete",
                Map.of("ids", StudioRestActionSupport.stringList(idList)),
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }
}
