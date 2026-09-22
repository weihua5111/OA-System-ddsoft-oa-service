package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioFolderApplicationService;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Studio 画布文件夹 REST（文档 17 C9）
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
    public R<String> add(@RequestBody StudioFolder entity) {
        Long id = studioFolderService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    @PutMapping
    public R<Void> edit(@RequestBody StudioFolder entity) {
        studioFolderService.update(entity);
        return R.ok();
    }

    /** 删夹：夹内画布回根 */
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
