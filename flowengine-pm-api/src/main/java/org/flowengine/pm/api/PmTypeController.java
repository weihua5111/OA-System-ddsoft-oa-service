package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.pm.application.PmTypeApplicationService;
import org.flowengine.pm.domain.model.entity.PmProjectType;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 项目类型模板接口（20261127-chenweihua，契约 05 §2）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/type")
public class PmTypeController {

    private final PmTypeApplicationService typeService;

    @SaCheckPermission("pm:type:query")
    @GetMapping("/list")
    public R<List<PmProjectType>> list(@RequestParam(required = false) String name,
                                       @RequestParam(required = false) String status) {
        return R.ok(typeService.list(name, status));
    }

    @SaCheckPermission("pm:type:query")
    @GetMapping("/{id}")
    public R<PmProjectType> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(typeService.get(longId));
    }

    @SaCheckPermission("pm:type:add")
    @PostMapping
    public R<String> add(@RequestBody PmProjectType entity) {
        return R.ok("成功", String.valueOf(typeService.insert(entity)));
    }

    @SaCheckPermission("pm:type:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmProjectType entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(typeService.update(entity));
    }

    @SaCheckPermission("pm:type:edit")
    @PostMapping("/{id}/publish")
    public R<Integer> publish(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(typeService.publish(longId));
    }

    @SaCheckPermission("pm:type:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的类型");
        }
        typeService.delete(idList);
        return R.ok();
    }
}