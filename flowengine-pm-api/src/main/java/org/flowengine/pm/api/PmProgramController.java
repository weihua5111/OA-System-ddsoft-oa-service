package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmProgramApplicationService;
import org.flowengine.pm.domain.model.entity.PmProgram;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 项目集接口（20261127-chenweihua，契约 05 §1）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/program")
public class PmProgramController {

    private final PmProgramApplicationService programService;

    @SaCheckPermission("pm:program:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmProgram>> page(@RequestParam(defaultValue = "1") Integer pageNum,
                                            @RequestParam(defaultValue = "10") Integer pageSize,
                                            @RequestParam(required = false) String name,
                                            @RequestParam(required = false) String status) {
        return R.ok(TableDataInfo.build(programService.page(pageNum, pageSize, name, status)));
    }

    @SaCheckPermission("pm:program:query")
    @GetMapping("/tree")
    public R<List<Map<String, Object>>> tree() {
        return R.ok(programService.tree());
    }

    @SaCheckPermission("pm:program:query")
    @GetMapping("/{id}")
    public R<PmProgram> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(programService.get(longId));
    }

    @SaCheckPermission("pm:program:query")
    @GetMapping("/{id}/overview")
    public R<Map<String, Object>> overview(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(programService.overview(longId));
    }

    @SaCheckPermission("pm:program:add")
    @PostMapping
    public R<String> add(@RequestBody PmProgram entity) {
        return R.ok("成功", String.valueOf(programService.insert(entity)));
    }

    @SaCheckPermission("pm:program:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmProgram entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(programService.update(entity));
    }

    @SaCheckPermission("pm:program:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的项目集");
        }
        programService.delete(idList);
        return R.ok();
    }
}