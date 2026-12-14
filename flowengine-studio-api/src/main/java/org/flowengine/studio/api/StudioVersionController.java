package org.flowengine.studio.api;

import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioVersionApplicationService;
import org.flowengine.studio.domain.model.entity.StudioVersion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 版本快照 REST 接口
 * <p>
 * 「恢复」用 POST 而不是 PUT —— 它不是在改版本记录本身，
 * 而是以该版本为源去覆盖页面内容，对调用方来说是一次「触发动作」而非「替换资源」。
 * <p>
 * 「恢复」必须失效 preview-bundle 缓存：restore 会经
 * {@code studioPageApplicationService.update} 覆盖 studio_page.content，
 * 而 content 正是 StudioPreviewBundle.pages 的字段之一——原先不失效缓存，
 * 恢复版本后预览仍显示恢复前的旧内容（最长 5 分钟）。
 * save（存版本）只写 studio_version 表、不进 bundle，故不需要失效。
 * <p>
 * <b>20261214</b>：原先这里挂的是 {@code @CacheEvict(allEntries = true)}，恢复一个版本就把
 * <b>所有项目</b>的预览包缓存清空。实际上 restore 走的就是页面服务的 {@code update}，
 * 而它本身已经按 {@code exist.getProjectId()} 精准失效过了 —— 这条全清注解纯属多余，直接摘掉。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/version")
@SaCheckLogin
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
        // 不可 R.ok(String.valueOf(id))——会命中 ok(String msg)，data 为空
        return R.ok("操作成功", String.valueOf(id));
    }

    /** 恢复到指定版本（预览包缓存由页面服务按 projectId 精准失效） */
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
