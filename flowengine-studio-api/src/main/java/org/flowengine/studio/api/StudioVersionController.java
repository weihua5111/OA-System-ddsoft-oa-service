package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Studio 版本快照 REST 接口
 * <p>
 * 20260916-chenweihua: 「恢复」用 POST 而不是 PUT —— 它不是在改版本记录本身，
 * 而是以该版本为源去覆盖页面内容，对调用方来说是一次「触发动作」而非「替换资源」。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/version")
public class StudioVersionController {

    private final StudioVersionApplicationService studioVersionService;

    /** 查询某项目的版本列表（不含 snapshot 大字段） */
    @GetMapping("/list/{projectId}")
    public R<List<StudioVersion>> list(@PathVariable String projectId) {
        Long longId = StudioIds.parse(projectId);
        if (longId == null) {
            log.warn("[StudioVersion] 无效的项目ID格式: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioVersionService.selectListByProject(longId));
    }

    /**
     * 保存版本
     * <p>
     * 请求体中的 snapshot 必须是「与页面 content 同构的 JSON 字符串」，后端原样留档不解析。
     */
    @PostMapping
    public R<String> add(@RequestBody StudioVersion entity) {
        Long id = studioVersionService.insert(entity);
        // 20260922-chenweihua: 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 恢复到指定版本 */
    @PostMapping("/restore/{id}")
    public R<Void> restore(@PathVariable String id) {
        Long longId = StudioIds.parse(id);
        if (longId == null) {
            log.warn("[StudioVersion] 无效的版本ID格式: {}", id);
            return R.fail("版本ID格式错误");
        }
        studioVersionService.restore(longId);
        return R.ok();
    }
}
