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
        return R.ok(String.valueOf(id));
    }

    /** 更新变量集合（含 tokens） */
    @PutMapping
    public R<Void> edit(@RequestBody StudioTokenCollection entity) {
        studioTokenCollectionService.update(entity);
        return R.ok();
    }
}
