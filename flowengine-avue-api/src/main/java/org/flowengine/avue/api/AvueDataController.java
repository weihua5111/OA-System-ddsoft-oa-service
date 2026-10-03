package org.flowengine.avue.api;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.AvueDataService;
import org.flowengine.avue.application.AvueFieldRefService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * 20261003-chenweihua：Avue 表格运行时数据接口
 * <p>
 * 只接受 avue_config.id，不接受真实表名——物理表名由绑定表解析得出，
 * 这是"任意表访问"类注入的第一道闸门。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/avue/data")
public class AvueDataController {

    private final AvueDataService dataService;
    private final AvueFieldRefService refService;

    @SaCheckPermission("avue:crud:query")
    @GetMapping("/{configId}/page")
    public R<Map<String, Object>> page(@PathVariable String configId,
                                       @RequestParam(defaultValue = "1") Long page,
                                       @RequestParam(defaultValue = "20") Long limit,
                                       @RequestParam(required = false) String sortField,
                                       @RequestParam(required = false) String sortOrder,
                                       @RequestParam Map<String, Object> params) {
        // 分页与排序参数不是业务字段，先摘出去，剩下的才是搜索条件
        params.remove("page");
        params.remove("limit");
        params.remove("sortField");
        params.remove("sortOrder");
        return R.ok(dataService.page(configId, page == null ? 1 : page, limit == null ? 20 : limit,
                params, sortField, sortOrder));
    }

    @SaCheckPermission("avue:crud:query")
    @GetMapping("/{configId}/{rowId}")
    public R<Map<String, Object>> get(@PathVariable String configId, @PathVariable String rowId) {
        return R.ok(dataService.get(configId, rowId));
    }

    @SaCheckPermission("avue:crud:add")
    @PostMapping("/{configId}")
    public R<Map<String, Object>> add(@PathVariable String configId, @RequestBody Map<String, Object> data) {
        return R.ok(dataService.add(configId, data));
    }

    @SaCheckPermission("avue:crud:edit")
    @PutMapping("/{configId}/{rowId}")
    public R<Void> edit(@PathVariable String configId, @PathVariable String rowId,
                        @RequestBody Map<String, Object> data) {
        dataService.edit(configId, rowId, data);
        return R.ok();
    }

    @SaCheckPermission("avue:crud:remove")
    @DeleteMapping("/{configId}/{rowIds}")
    public R<Integer> remove(@PathVariable String configId, @PathVariable String rowIds) {
        List<String> ids = Arrays.stream(rowIds.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return R.ok(dataService.delete(configId, ids));
    }

    /**
     * 列数据引用选项：给下拉类列的 dicUrl 用。
     * rowValue 为当前行过滤值（级联列：父字段选中值，URL 编码后传入），为空时走固定过滤。
     */
    @SaCheckPermission("avue:crud:query")
    @GetMapping("/ref/{configId}/{field}")
    public R<List<Map<String, Object>>> ref(@PathVariable String configId, @PathVariable String field,
                                            @RequestParam(required = false) String rowValue) {
        return R.ok(refService.options(configId, field, rowValue));
    }

    /**
     * Excel 批量导入：仅 crud 直存行为放行，单事务写入
     *
     * @return {total, success}
     */
    @SaCheckPermission("avue:crud:add")
    @PostMapping("/{configId}/import")
    public R<Map<String, Object>> importRows(@PathVariable String configId,
                                             @RequestBody List<Map<String, Object>> rows) {
        return R.ok(dataService.importRows(configId, rows));
    }
}
