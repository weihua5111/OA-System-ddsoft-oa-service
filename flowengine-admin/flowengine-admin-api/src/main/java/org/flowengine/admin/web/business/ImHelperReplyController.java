package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.ImHelperReplyService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperReply;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * IM 聊天回复控制器
 * 路径：/system/im/helper/reply
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feImHelperReplyController")
@RequestMapping("/system/im/helper/reply")
@RequiredArgsConstructor
public class ImHelperReplyController {

    private final ImHelperReplyService service;

    @SaCheckPermission("system:imHelper:list")
    @GetMapping("/page")
    public R<PageVO<ImHelperReply>> page(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(service.page(pageNo, pageSize));
    }

    @SaCheckPermission("system:imHelper:query")
    @GetMapping("/default")
    public R<ImHelperReply> defaultReply() {
        return R.ok(service.getDefaultReply());
    }

    @SaCheckPermission("system:imHelper:query")
    @GetMapping("/{id}")
    public R<ImHelperReply> getById(@PathVariable Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckPermission("system:imHelper:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody ImHelperReply entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:imHelper:edit")
    @PostMapping("/default")
    public R<Void> saveDefault(@Validated @RequestBody ImHelperReply entity) {
        return service.saveDefaultReply(entity) ? R.ok() : R.fail();
    }

    @SaCheckPermission("system:imHelper:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return service.deleteById(id) ? R.ok() : R.fail();
    }
}