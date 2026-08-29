package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.ImHelperWelcomeService;
import org.flowengine.admin.domain.model.business.entity.ImHelperWelcome;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM 开场白控制器
 * 路径：/system/im/helper/welcome
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feImHelperWelcomeController")
@RequestMapping("/system/im/helper/welcome")
@RequiredArgsConstructor
public class ImHelperWelcomeController {

    private final ImHelperWelcomeService service;

    @SaCheckPermission("system:imHelper:list")
    @GetMapping("/list")
    public R<List<ImHelperWelcome>> list() {
        return R.ok(service.list());
    }

    @SaCheckPermission("system:imHelper:query")
    @GetMapping("/{id}")
    public R<ImHelperWelcome> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:imHelper:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody ImHelperWelcome entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:imHelper:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }
}