package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.ImHelperTipService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperTip;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM 提示词控制器
 * 路径：/system/im/helper/tip
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feImHelperTipController")
@RequestMapping("/system/im/helper/tip")
@RequiredArgsConstructor
public class ImHelperTipController {

    private final ImHelperTipService service;

    @SaCheckPermission("system:imHelper:list")
    @GetMapping("/page")
    public R<PageVO<ImHelperTip>> page(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(service.page(pageNo, pageSize));
    }

    @SaCheckPermission("system:imHelper:query")
    @GetMapping("/{id}")
    public R<ImHelperTip> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:imHelper:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody ImHelperTip entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:imHelper:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:imAssistant:list")
    @GetMapping("/assistantOptions")
    public R<List<?>> assistantOptions() {
        return R.ok(service.assistantOptions());
    }
}