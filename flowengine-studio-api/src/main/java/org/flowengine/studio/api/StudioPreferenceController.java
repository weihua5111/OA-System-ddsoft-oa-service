package org.flowengine.studio.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.studio.application.StudioPreferenceApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * Studio 偏好 REST 接口（文档 35 §3.3.1 / §3.3.2）
 * <p>
 * 用户偏好按当前登录用户隔离，项目偏好按项目共享。
 * 批量写入为增量语义：请求体内出现且值非 null 的键覆盖保存，值为 null 的键删除。
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/studio/preference")
@SaCheckLogin
public class StudioPreferenceController {

    private final StudioPreferenceApplicationService studioPreferenceService;

    /** 读取当前用户全部偏好 */
    @GetMapping("/user")
    public R<Map<String, String>> listUser() {
        return R.ok(studioPreferenceService.listUserPreferences());
    }

    /** 增量写入当前用户偏好 */
    @PostMapping("/user")
    public R<Void> batchSaveUser(@RequestBody Map<String, String> prefs) {
        studioPreferenceService.batchSaveUserPreferences(prefs);
        return R.ok();
    }

    /** 删除单条用户偏好（恢复默认值） */
    @DeleteMapping("/user/{key}")
    public R<Void> deleteUser(@PathVariable String key) {
        studioPreferenceService.deleteUserPreference(key);
        return R.ok();
    }

    /** 读取项目级偏好 */
    @GetMapping("/project/{projectId}")
    public R<Map<String, String>> listProject(@PathVariable String projectId) {
        Long longProjectId = StudioIds.parse(projectId);
        if (longProjectId == null) {
            log.warn("[StudioPreference] 无效的项目ID: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        return R.ok(studioPreferenceService.listProjectPreferences(longProjectId));
    }

    /** 增量写入项目级偏好 */
    @PostMapping("/project/{projectId}")
    public R<Void> batchSaveProject(@PathVariable String projectId,
                                    @RequestBody Map<String, String> prefs) {
        Long longProjectId = StudioIds.parse(projectId);
        if (longProjectId == null) {
            log.warn("[StudioPreference] 无效的项目ID: {}", projectId);
            return R.fail("项目ID格式错误");
        }
        studioPreferenceService.batchSaveProjectPreferences(longProjectId, prefs);
        return R.ok();
    }
}