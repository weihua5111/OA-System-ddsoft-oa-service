package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioFolderApplicationService;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 画布文件夹 REST（文档 17 C9）
 * <p>
 * StudioPreviewBundle 的 folders 字段来自本控制器所属的 studio_folder 表，
 * 所以新建/改名/删除文件夹后必须失效 preview-bundle 缓存，否则页面树与后端不一致（最长 5 分钟）。
 * 凡改动 project / pages / canvases / folders 四类数据的写接口，都必须失效该缓存。
 * <p>
 * <b>20261214 缓存失效口径</b>：原先三个写接口挂的是 {@code @CacheEvict(allEntries = true)}，
 * 改一个文件夹就把<b>所有项目</b>的预览包缓存清空。现在改为由应用层按
 * 「本次真正动过的 projectId」精准失效，Controller 不再承担缓存职责。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/folder")
@SaCheckLogin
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

    /** 新建文件夹；应用层按 projectId 精准失效预览包缓存。 */
    @PostMapping
    public R<String> add(@RequestBody StudioFolder entity) {
        Long id = studioFolderService.insert(entity);
        // 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 改名/改序；应用层按 projectId 精准失效预览包缓存。 */
    @PutMapping
    public R<Void> edit(@RequestBody StudioFolder entity) {
        studioFolderService.update(entity);
        return R.ok();
    }

    /** 删夹：夹内画布回根；应用层按 projectId 精准失效预览包缓存。 */
    @DeleteMapping("/{ids}")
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
