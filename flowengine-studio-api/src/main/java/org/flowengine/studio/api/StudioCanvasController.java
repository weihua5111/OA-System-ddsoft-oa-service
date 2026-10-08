package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioCanvasApplicationService;
import org.flowengine.studio.config.StudioCacheConfig;
import org.flowengine.studio.domain.model.entity.StudioCanvas;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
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

    /**
     * 新建画布（返回字符串 ID）
     * 20261008-chenweihua：新增画布改变项目结构，失效 preview-bundle 缓存。
     */
    @PostMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<String> add(@RequestBody StudioCanvas entity) {
        Long id = studioCanvasService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /**
     * 更新元信息，返回新 revision。
     * 20261008-chenweihua：保存后主动失效 preview-bundle 缓存，保证预览即时刷新。
     * 前端保存画布 body 不含 projectId（只有 id/revision/background），
     * 故不能用 key="#entity.projectId"（会得到 null 无法命中缓存项），改为 allEntries 全清。
     */
    @PutMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Integer> edit(@RequestBody StudioCanvas entity) {
        // 20261007-chenweihua：保存入口只写结构化 debug 日志，避免标准输出脱离统一采集。
        log.debug("[StudioSave] PUT /studio/canvas 到达: canvasId={}, revision={}, backgroundPresent={}",
                entity.getId(), entity.getRevision(), entity.getBackground() != null);
        return R.ok(studioCanvasService.update(entity));
    }

    /**
     * 20261008-chenweihua：排序变化影响预览顺序，失效 preview-bundle 缓存。
     */
    @PutMapping("/order")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> updateOrder(@RequestBody List<Map<String, Object>> orders) {
        studioCanvasService.updateSortOrders(orders);
        return R.ok();
    }

    /**
     * 从回收站恢复
     * 20261008-chenweihua：恢复画布改变项目结构，失效 preview-bundle 缓存。
     */
    @PutMapping("/restore/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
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
     * 20261008-chenweihua：删除画布改变项目结构，失效 preview-bundle 缓存。
     */
    @DeleteMapping("/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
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
     * 20261008-chenweihua：彻底删除画布改变项目结构，失效 preview-bundle 缓存。
     */
    @DeleteMapping("/purge/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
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
    /**
     * 20261008-chenweihua：画布归属文件夹变化影响预览结构，失效 preview-bundle 缓存。
     */
    @PutMapping("/folder")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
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
