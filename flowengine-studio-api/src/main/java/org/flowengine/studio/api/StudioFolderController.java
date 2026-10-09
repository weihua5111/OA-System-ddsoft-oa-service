package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioFolderApplicationService;
import org.flowengine.studio.config.StudioCacheConfig;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Studio 画布文件夹 REST（文档 17 C9）
 *
 * 20261009-chenweihua：三个写接口补@CacheEvict。
 * 原因：StudioPreviewBundle 的 folders 字段来自本控制器所属的 studio_folder 表，
 * 而本控制器原先完全没有失效注解——新建/改名/删除文件夹后，preview-bundle
 * 仍返回5 分钟内的旧缓存，导致页面树与后端不一致。
 * 凡改动 project / pages / canvases / folders 四类数据的写接口，都必须失效该缓存。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/folder")
public class StudioFolderController {

    private final StudioFolderApplicationService studioFolderService;

    @GetMapping("/list/{projectId}")
    public R<List<StudioFolder>> list(@PathVariable String projectId) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioFolder] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioFolderService.selectListByProject(longId));
    }

    @GetMapping("/{id}")
    public R<StudioFolder> getInfo(@PathVariable String id) {
        Long longId = StudioIds.parse(id);
        if (longId == null) {
            log.warn("[StudioFolder] 无效的文件夹ID格式: {}", id);
            return R.fail("文件夹ID格式错误");
        }
        return R.ok(studioFolderService.selectById(longId));
    }

    @PostMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<String> add(@RequestBody StudioFolder entity) {
        Long id = studioFolderService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    @PutMapping
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> edit(@RequestBody StudioFolder entity) {
        studioFolderService.update(entity);
        return R.ok();
    }

    /** 删夹：夹内画布回根 */
    @DeleteMapping("/{ids}")
    @CacheEvict(value = StudioCacheConfig.PREVIEW_BUNDLE_CACHE, allEntries = true, cacheManager = "studioCacheManager")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioFolder] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的文件夹");
        }
        studioFolderService.deleteByIds(idList);
        return R.ok();
    }
}
