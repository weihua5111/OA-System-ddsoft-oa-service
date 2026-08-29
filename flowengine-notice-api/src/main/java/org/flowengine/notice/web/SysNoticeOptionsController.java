package org.flowengine.notice.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.notice.application.service.SysNoticeOptionsService;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 通知选项控制器
 * 迁移自: jeespring notice/OaNoticeController
 */
@Slf4j
@RestController
@RequestMapping("/notice/options")
@RequiredArgsConstructor
public class SysNoticeOptionsController {

    private final SysNoticeOptionsService optionsService;

    @SaCheckPermission("notice:options:query")
    @GetMapping("/list")
    public R<List<SysNoticeOptions>> list(
            @RequestParam(required = false) String userId,
            @RequestParam(required = false, defaultValue = "1") String optionType) {
        if (userId != null && !userId.isEmpty()) {
            return R.ok(optionsService.listByUserId(userId, optionType));
        }
        return R.ok(optionsService.listAll());
    }

    @SaCheckPermission("notice:options:query")
    @GetMapping("/{id}")
    public R<SysNoticeOptions> getById(@PathVariable String id) {
        return R.ok(optionsService.getById(id));
    }

    @SaCheckPermission("notice:options:add")
    @PostMapping
    public R<Void> save(@RequestBody SysNoticeOptions options) {
        optionsService.save(options);
        return R.ok();
    }

    @SaCheckPermission("notice:options:edit")
    @PutMapping
    public R<Void> update(@RequestBody SysNoticeOptions options) {
        optionsService.save(options);
        return R.ok();
    }

    @SaCheckPermission("notice:options:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        optionsService.delete(id);
        return R.ok();
    }

    @SaCheckPermission("notice:options:add")
    @PostMapping("/init")
    public R<Void> initUserOptions(
            @RequestParam String userId,
            @RequestParam(required = false, defaultValue = "1") String optionType,
            @RequestParam(required = false, defaultValue = "admin") String createBy) {
        optionsService.initUserOptions(userId, optionType, createBy);
        return R.ok();
    }

    /**
     * 批量保存通知选项
     */
    @SaCheckPermission("notice:options:edit")
    @PostMapping("/batch")
    public R<Integer> batchSave(@RequestBody List<SysNoticeOptions> optionsList) {
        return R.ok(optionsService.batchSave(optionsList));
    }
}
