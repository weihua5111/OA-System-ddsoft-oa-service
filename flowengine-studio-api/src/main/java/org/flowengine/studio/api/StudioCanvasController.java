package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioCanvasApplicationService;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Studio 画布 REST（文档 17 N1）
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/canvas")
public class StudioCanvasController {

    private final StudioCanvasApplicationService studioCanvasService;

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

    /** 新建画布（返回字符串 ID） */
    @PostMapping
    public R<String> add(@RequestBody StudioCanvas entity) {
        Long id = studioCanvasService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /**
     * 更新元信息，返回新 revision。
     * 20261009-chenweihua：已移除后端 preview-bundle 缓存，保存后预览直查库即时生效，
     * 无需再考虑缓存失效 key 的问题。
     */
    @PutMapping
    public R<Integer> edit(@RequestBody StudioCanvas entity) {
        // 20261007-chenweihua：保存入口只写结构化 debug 日志，避免标准输出脱离统一采集。
        log.debug("[StudioSave] PUT /studio/canvas 到达: canvasId={}, revision={}, backgroundPresent={}",
                entity.getId(), entity.getRevision(), entity.getBackground() != null);
        return R.ok(studioCanvasService.update(entity));
    }

    /** 批量更新画布排序 */
    @PutMapping("/order")
    public R<Void> updateOrder(@RequestBody List<Map<String, Object>> orders) {
        studioCanvasService.updateSortOrders(orders);
        return R.ok();
    }

    /**
     * 从回收站恢复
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
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioCanvas] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的画布");
        }
        studioCanvasService.softDeleteByIds(idList);
        return R.ok();
    }

    /**
     * 回收站彻底删除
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
