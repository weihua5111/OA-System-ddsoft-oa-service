package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioTokenCollectionApplicationService;
import org.flowengine.studio.domain.model.entity.StudioTokenCollection;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Studio 变量集合（Design Token）REST 接口
 * <p>
 * 20260916-chenweihua: 路径用 /studio/token 而不是 /studio/tokenCollection ——
 * 前端与设计稿里都统一称其为「变量」，接口路径跟随界面用语，避免两套叫法。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/token")
public class StudioTokenCollectionController {

    private final StudioTokenCollectionApplicationService studioTokenCollectionService;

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
        Long id = studioTokenCollectionService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 更新变量集合（含 tokens） */
    @PutMapping
    public R<Void> edit(@RequestBody StudioTokenCollection entity) {
        studioTokenCollectionService.update(entity);
        return R.ok();
    }

    /**
     * 批量删除变量集合。内置只读集合由应用层拒绝删除。
     * 文档 08 §7.4.1 G4。20260919-chenweihua
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = StudioIds.parseList(ids);
        if (idList.isEmpty()) {
            log.warn("[StudioTokenCollection] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的变量集合");
        }
        studioTokenCollectionService.deleteByIds(idList);
        return R.ok();
    }
}
