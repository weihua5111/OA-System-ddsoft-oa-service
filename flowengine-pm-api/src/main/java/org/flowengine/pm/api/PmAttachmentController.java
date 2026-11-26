package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmAttachmentApplicationService;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 多态附件接口（20261127-chenweihua，契约 05 §20）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/attachment")
public class PmAttachmentController {

    private final PmAttachmentApplicationService attachmentService;

    @SaCheckPermission("pm:attachment:query")
    @GetMapping("/list")
    public R<List<PmAttachment>> list(@RequestParam String targetType, @RequestParam String targetId) {
        Long tid = PmIds.parse(targetId);
        if (tid == null) {
            return R.fail("目标ID格式错误");
        }
        return R.ok(attachmentService.list(targetType, tid));
    }

    @SaCheckPermission("pm:attachment:add")
    @PostMapping
    public R<String> add(@RequestBody PmAttachment entity) {
        return R.ok("成功", String.valueOf(attachmentService.insert(entity)));
    }

    @SaCheckPermission("pm:attachment:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的附件");
        }
        attachmentService.delete(idList);
        return R.ok();
    }
}