package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.ImAssistantService;
import org.flowengine.admin.domain.model.business.entity.ImAssistant;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM 小助手控制器
 * 路径：/system/im/assistant
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feImAssistantController")
@RequestMapping("/system/im/assistant")
@RequiredArgsConstructor
public class ImAssistantController {

    private final ImAssistantService service;

    @SaCheckPermission("system:imAssistant:list")
    @GetMapping("/list")
    public R<List<ImAssistant>> list() {
        return R.ok(service.listAll());
    }

    @SaCheckPermission("system:imAssistant:query")
    @GetMapping("/{id}")
    public R<ImAssistant> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:imAssistant:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody ImAssistant entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:imAssistant:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }
}