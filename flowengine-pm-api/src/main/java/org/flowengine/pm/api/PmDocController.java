package org.flowengine.pm.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.pm.application.PmDocApplicationService;
import org.flowengine.pm.domain.model.entity.PmDocDir;
import org.flowengine.pm.domain.model.entity.PmDocVersion;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 文档库接口（20261127-chenweihua，契约 05 §18）
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/pm/doc")
public class PmDocController {

    private final PmDocApplicationService docService;

    @SaCheckPermission("pm:doc:query")
    @GetMapping("/dir-tree")
    public R<List<Map<String, Object>>> dirTree(@RequestParam String projectId) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(docService.dirTree(pid));
    }

    @SaCheckPermission("pm:doc:add")
    @PostMapping("/dir")
    public R<String> addDir(@RequestBody PmDocDir entity) {
        return R.ok("成功", String.valueOf(docService.insertDir(entity)));
    }

    @SaCheckPermission("pm:doc:edit")
    @PutMapping("/dir")
    public R<Void> editDir(@RequestBody PmDocDir entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        docService.updateDir(entity);
        return R.ok();
    }

    @SaCheckPermission("pm:doc:remove")
    @DeleteMapping("/dir/{ids}")
    public R<Void> removeDir(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的目录");
        }
        docService.deleteDir(idList);
        return R.ok();
    }

    @SaCheckPermission("pm:doc:query")
    @GetMapping("/page")
    public R<TableDataInfo<PmDocument>> page(@RequestParam String projectId,
                                             @RequestParam(required = false) String dirId,
                                             @RequestParam(defaultValue = "1") Integer pageNum,
                                             @RequestParam(defaultValue = "20") Integer pageSize) {
        Long pid = PmIds.parse(projectId);
        if (pid == null) {
            return R.fail("项目ID格式错误");
        }
        return R.ok(TableDataInfo.build(docService.page(pageNum, pageSize, pid, PmIds.parse(dirId))));
    }

    @SaCheckPermission("pm:doc:query")
    @GetMapping("/{id}")
    public R<Map<String, Object>> get(@PathVariable String id) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(docService.get(longId));
    }

    @SaCheckPermission("pm:doc:add")
    @PostMapping
    public R<String> add(@RequestBody PmDocument entity) {
        return R.ok("成功", String.valueOf(docService.insert(entity)));
    }

    @SaCheckPermission("pm:doc:edit")
    @PostMapping("/{id}/version")
    public R<Integer> newVersion(@PathVariable String id, @RequestBody PmDocVersion input) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        return R.ok(docService.newVersion(longId, input));
    }

    @SaCheckPermission("pm:doc:edit")
    @PutMapping
    public R<Integer> edit(@RequestBody PmDocument entity) {
        if (entity.getId() == null) {
            return R.fail("ID不能为空");
        }
        return R.ok(docService.update(entity));
    }

    @SaCheckPermission("pm:doc:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = PmIds.parseList(ids);
        if (idList.isEmpty()) {
            return R.fail("请选择要删除的文档");
        }
        docService.delete(idList);
        return R.ok();
    }

    @SaCheckPermission("pm:doc:edit")
    @PostMapping("/{id}/accept")
    public R<Void> accept(@PathVariable String id, @RequestBody Map<String, String> cmd) {
        Long longId = PmIds.parse(id);
        if (longId == null) {
            return R.fail("ID格式错误");
        }
        docService.accept(longId, cmd.get("status"));
        return R.ok();
    }
}