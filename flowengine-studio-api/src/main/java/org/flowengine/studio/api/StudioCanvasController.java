package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioCanvasApplicationService;
import org.flowengine.studio.application.action.StudioWriteActionPort;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 画布 REST（文档 17 N1）
 * <p>
 * <b>20261214 缓存失效口径</b>：本类的写接口原先都挂
 * {@code @CacheEvict(allEntries = true)}，改一次画布就把<b>所有项目</b>的预览包缓存清空。
 * 现在改为由应用层按「本次真正动过的 projectId」精准失效（画布写路径本来就为了归属校验
 * 把画布行读出来了，项目 ID 是现成的），Controller 不再承担缓存职责。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/canvas")
@SaCheckLogin
public class StudioCanvasController {

    private final StudioCanvasApplicationService studioCanvasService;
    private final StudioWriteActionPort studioWriteActionPort;

    /** 项目下画布列表（不含回收站） */
    @GetMapping("/list/{projectId}")
    public R<List<StudioCanvas>> list(@PathVariable String projectId) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioCanvas] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioCanvasService.selectListByProject(longId));
    }

    /** 回收站列表（文档 17 N3） */
    @GetMapping("/trash/{projectId}")
    public R<List<StudioCanvas>> trash(@PathVariable String projectId) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioCanvas] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioCanvasService.selectTrashByProject(longId));
    }

    @GetMapping("/{id}")
    public R<StudioCanvas> getInfo(@PathVariable String id) {
        Long longId = StudioIds.parse(id);
        if (longId == null) {
            log.warn("[StudioCanvas] 无效的画布ID格式: {}", id);
            return R.fail("画布ID格式错误");
        }
        return R.ok(studioCanvasService.selectById(longId));
    }

    /**
     * 新建画布（返回字符串 ID）
     * 新增画布改变项目结构，应用层按 projectId 精准失效 preview-bundle 缓存。
     */
    @PostMapping
    public R<String> add(@RequestBody StudioCanvas entity) {
        // 20261227-chenweihua：新增画布统一委派 Action Gateway（studio.canvas.create）。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "projectId", StudioRestActionSupport.text(entity.getProjectId()));
        StudioRestActionSupport.putIfNotNull(args, "canvasName", entity.getCanvasName());
        StudioRestActionSupport.putIfNotNull(args, "width", entity.getWidth());
        StudioRestActionSupport.putIfNotNull(args, "height", entity.getHeight());
        StudioRestActionSupport.putIfNotNull(args, "background", entity.getBackground());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.canvas.create", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        String canvasId = StudioRestActionSupport.text(StudioRestActionSupport.result(outcome), "canvasId");
        return R.ok("操作成功", canvasId);
    }

    /**
     * 更新元信息，返回新 revision。
     * <p>
     * 前端保存画布 body 不含 projectId（只有 id/revision/background），所以不能在注解上用
     * {@code key="#entity.projectId"}（会得到 null、失效打空）。应用层按库里读出的
     * {@code exist.getProjectId()} 精准失效。
     */
    @PutMapping
    public R<Integer> edit(@RequestBody StudioCanvas entity) {
        // 保存入口只写结构化 debug 日志，避免标准输出脱离统一采集。
        log.debug("[StudioSave] PUT /studio/canvas 到达: canvasId={}, revision={}, backgroundPresent={}",
                entity.getId(), entity.getRevision(), entity.getBackground() != null);
        // 20261227-chenweihua：画布保存统一委派 Action Gateway（studio.canvas.update）。
        Map<String, Object> args = new LinkedHashMap<>();
        StudioRestActionSupport.putIfNotNull(args, "canvasId", StudioRestActionSupport.text(entity.getId()));
        StudioRestActionSupport.putIfNotNull(args, "revision", entity.getRevision());
        StudioRestActionSupport.putIfNotNull(args, "canvasName", entity.getCanvasName());
        StudioRestActionSupport.putIfNotNull(args, "width", entity.getWidth());
        StudioRestActionSupport.putIfNotNull(args, "height", entity.getHeight());
        StudioRestActionSupport.putIfNotNull(args, "background", entity.getBackground());
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.canvas.update", args,
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok(StudioRestActionSupport.integerValue(StudioRestActionSupport.result(outcome).get("revision")));
    }

    /**
     * 排序变化影响预览顺序，应用层按去重后的 projectId 精准失效。
     */
    @PutMapping("/order")
    public R<Void> updateOrder(@RequestBody List<Map<String, Object>> orders) {
        // 20261227-chenweihua：画布排序统一委派 Action Gateway（studio.canvas.sort）。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.canvas.sort",
                Map.of("orders", orders == null ? List.of() : orders),
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }

    /**
     * 从回收站恢复
     * 恢复画布改变项目结构，应用层按 projectId 精准失效。
     */
    @PutMapping("/restore/{ids}")
    public R<Void> restore(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要恢复的画布");
        }
        studioCanvasService.restoreByIds(idList);
        return R.ok();
    }

    /**
     * 软删进回收站
     * 删除画布改变项目结构，应用层按 projectId 精准失效。
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioCanvas] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的画布");
        }
        // 20261227-chenweihua：软删画布统一委派 Action Gateway（studio.canvas.delete）。
        Map<String, Object> outcome = studioWriteActionPort.invoke("studio.canvas.delete",
                Map.of("ids", StudioRestActionSupport.stringList(idList)),
                StudioRestActionSupport.requestKey(), StudioRestActionSupport.confirmCode());
        if (!StudioRestActionSupport.isSuccess(outcome)) {
            return StudioRestActionSupport.fail(outcome);
        }
        return R.ok();
    }

    /**
     * 回收站彻底删除
     * 彻底删除画布改变项目结构，应用层按 projectId 精准失效。
     */
    @DeleteMapping("/purge/{ids}")
    public R<Void> purge(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要彻底删除的画布");
        }
        studioCanvasService.purgeByIds(idList);
        return R.ok();
    }

    /**
     * 设置画布归属文件夹（文档 17 C9）。
     * body: { "id": "画布id", "folderId": "文件夹id"|null }
     * <p>
     * 画布归属文件夹变化影响预览结构，应用层按 projectId 精准失效。
     */
    @PutMapping("/folder")
    public R<Void> assignFolder(@RequestBody Map<String, Object> body) {
        Object idObj = body == null ? null : body.get("id");
        if (idObj == null) {
            return R.fail("画布ID不能为空");
        }
        Long canvasId = StudioIds.parse(String.valueOf(idObj));
        if (canvasId == null) {
            return R.fail("画布ID格式错误");
        }
        Long folderId = null;
        Object folderObj = body.get("folderId");
        if (folderObj != null && !String.valueOf(folderObj).isBlank() && !"null".equalsIgnoreCase(String.valueOf(folderObj))) {
            folderId = StudioIds.parse(String.valueOf(folderObj));
            if (folderId == null) {
                return R.fail("文件夹ID格式错误");
            }
        }
        studioCanvasService.assignFolder(canvasId, folderId);
        return R.ok();
    }
}
