package org.flowengine.superform.api;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.superform.application.SuperFormCollaborationService;
import org.flowengine.superform.application.SuperFormInstanceApplicationService;
import org.flowengine.superform.application.table.SuperFormTableDataService;
import org.flowengine.superform.application.table.SuperFormTableSchemaService;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;
import org.flowengine.superform.domain.model.entity.SuperFormTableDef;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 超级表格 tab 的行级 REST 接口
 * <p>
 * 超级表格的行数据落在超级表单域的专属物理表 fe_sf_tbl_&lt;configId&gt;，
 * 不写入任何现有表。列定义来自固化在 super_form_table_def 的快照。
 *
 * 20261108-chenweihua：新增超级表格行级接口。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/superform/instance/{instanceId}/table/{configId}")
public class SuperFormInstanceTableController {

    private final SuperFormInstanceApplicationService instanceService;
    private final SuperFormTableSchemaService tableSchemaService;
    private final SuperFormTableDataService tableDataService;
    private final SuperFormCollaborationService collaborationService;

    /**
     * 该 tab 的列定义（供前端渲染表头与表单）
     */
    @GetMapping("/columns")
    public R<List<Map<String, Object>>> columns(@PathVariable String instanceId, @PathVariable String configId) {
        SuperFormTableDef def = tableDefOf(configId);
        List<SuperFormTableSchemaService.ColumnDef> columns =
                tableSchemaService.readColumns(def.getColumnJson());
        List<Map<String, Object>> result = new ArrayList<>(columns.size());
        for (SuperFormTableSchemaService.ColumnDef column : columns) {
            result.add(Map.of(
                    "prop", column.prop(),
                    "label", column.label() == null ? column.prop() : column.label(),
                    "type", column.type() == null ? "input" : column.type()));
        }
        return R.ok(result);
    }

    /**
     * 行分页查询
     * <p>
     * 20261108-chenweihua：额外接收以 {@code filter_} 开头的查询参数作为按列过滤条件，
     * 这样前端可以直接复用 avue 搜索栏（它按 option 的列配置生成条件）。
     */
    @GetMapping("/page")
    public R<Map<String, Object>> page(@PathVariable String instanceId,
                                       @PathVariable String configId,
                                       @RequestParam(defaultValue = "1") Integer page,
                                       @RequestParam(defaultValue = "20") Integer limit,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String sortField,
                                       @RequestParam(required = false) String sortOrder,
                                       @RequestParam Map<String, String> allParams) {
        Long instanceIdValue = parseIdSafely(instanceId);
        if (instanceIdValue == null) {
            return R.fail("实例ID格式错误");
        }
        // 校验实例存在：否则请求会落进"表存在但实例不存在"的空数据，看起来像"没有数据"
        instanceService.requireInstance(instanceIdValue);
        SuperFormTableDef def = tableDefOf(configId);
        List<SuperFormTableSchemaService.ColumnDef> columns =
                tableSchemaService.readColumns(def.getColumnJson());
        Map<String, Object> result = tableDataService.page(def.getTableName(), columns, instanceIdValue,
                page == null ? 1 : page, limit == null ? 20 : limit, keyword, sortField, sortOrder,
                extractFilters(allParams));
        return R.ok(result);
    }

    /**
     * 新增行
     */
    @PostMapping
    public R<String> add(@PathVariable String instanceId, @PathVariable String configId,
                         @RequestBody Map<String, Object> data) {
        Long instanceIdValue = parseIdSafely(instanceId);
        if (instanceIdValue == null) {
            return R.fail("实例ID格式错误");
        }
        SuperFormInstance instance = instanceService.requireInstance(instanceIdValue);
        SuperFormTableDef def = tableDefOf(configId);
        List<SuperFormTableSchemaService.ColumnDef> columns =
                tableSchemaService.readColumns(def.getColumnJson());
        /**
         * 20261109-chenweihua：新增行也要校验权限。
         * <p>
         * 之前只校验「实例存在」，等于任何登录用户都能往别人的实例里塞数据。
         * 口径与详情页一致：创建人/负责人/协作人可新增，被分享人只读。
         */
        collaborationService.requireRowCreatable(instance);
        long rowId = tableDataService.add(def.getTableName(), columns, instanceIdValue, data);
        // 20261108-chenweihua：超级表格的行增删改也要进操作日志
        collaborationService.writeLog(instanceIdValue, "create", "table", String.valueOf(rowId),
                def.getTableName(), "新增表格行");
        // 双参重载：R.ok(String) 那个重载只设 msg，data 会是 null
        return R.ok("新增成功", String.valueOf(rowId));
    }

    /**
     * 修改行
     */
    @PutMapping("/{rowId}")
    public R<Void> edit(@PathVariable String instanceId, @PathVariable String configId,
                         @PathVariable String rowId, @RequestBody Map<String, Object> data) {
        Long instanceIdValue = parseIdSafely(instanceId);
        Long rowIdValue = parseIdSafely(rowId);
        if (instanceIdValue == null || rowIdValue == null) {
            return R.fail("ID格式错误");
        }
        SuperFormInstance instance = instanceService.requireInstance(instanceIdValue);
        SuperFormTableDef def = tableDefOf(configId);
        List<SuperFormTableSchemaService.ColumnDef> columns =
                tableSchemaService.readColumns(def.getColumnJson());
        // 20261109-chenweihua：编辑前校验行归属（创建人/负责人可改任意行，协作人只能改自己的）
        collaborationService.requireRowWritable(instance,
                tableDataService.creatorOf(def.getTableName(), instanceIdValue, rowIdValue));
        tableDataService.edit(def.getTableName(), columns, instanceIdValue, rowIdValue, data);
        collaborationService.writeLog(instanceIdValue, "update", "table", rowId,
                def.getTableName(), "编辑表格行");
        return R.ok();
    }

    /**
     * 批量删除行
     */
    @DeleteMapping("/{rowIds}")
    public R<Integer> remove(@PathVariable String instanceId, @PathVariable String configId,
                             @PathVariable String rowIds) {
        Long instanceIdValue = parseIdSafely(instanceId);
        if (instanceIdValue == null) {
            return R.fail("实例ID格式错误");
        }
        SuperFormInstance instance = instanceService.requireInstance(instanceIdValue);
        List<Long> ids = parseIdListSafely(rowIds);
        if (ids.isEmpty()) {
            return R.fail("请选择要删除的数据");
        }
        SuperFormTableDef def = tableDefOf(configId);
        // 20261109-chenweihua：批量删除要逐行校验归属：协作人不能删别人（或创建人）的行
        for (Long rowId : ids) {
            collaborationService.requireRowWritable(instance,
                    tableDataService.creatorOf(def.getTableName(), instanceIdValue, rowId));
        }
        int rows = tableDataService.delete(def.getTableName(), instanceIdValue, ids);
        collaborationService.writeLog(instanceIdValue, "delete", "table", String.join(",", ids.stream().map(String::valueOf).toList()),
                def.getTableName(), "删除表格行 " + rows + " 条");
        return R.ok(rows);
    }

    // ===================== 私有工具方法 =====================

    /** 列过滤条件的查询参数前缀：filter_&lt;列名&gt;=&lt;值&gt; */
    private static final String FILTER_PREFIX = "filter_";

    /**
     * 抽取按列过滤的条件。
     * <p>
     * 20261108-chenweihua：avue 搜索栏按列生成条件，这里用固定前缀承载，
     * 避免与 page / limit / keyword / sortField 这些保留参数撞名。
     * 列名是否合法由数据服务按列白名单再校验一次。
     */
    private Map<String, String> extractFilters(Map<String, String> allParams) {
        Map<String, String> filters = new LinkedHashMap<>();
        if (allParams == null) {
            return filters;
        }
        for (Map.Entry<String, String> entry : allParams.entrySet()) {
            String key = entry.getKey();
            if (key == null || !key.startsWith(FILTER_PREFIX)) {
                continue;
            }
            String column = key.substring(FILTER_PREFIX.length());
            if (!column.isEmpty()) {
                filters.put(column, entry.getValue());
            }
        }
        return filters;
    }

    /** 取超级表格定义（缺失则现场固化并建表） */
    private SuperFormTableDef tableDefOf(String configId) {
        Long configIdValue = parseIdSafely(configId);
        if (configIdValue == null) {
            throw new ServiceException("表格配置ID格式错误");
        }
        return instanceService.requireTableDef(configIdValue);
    }

    /** 安全解析单个 String ID 为 Long */
    private Long parseIdSafely(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 安全解析逗号分隔的 String ID 列表 */
    private List<Long> parseIdListSafely(String ids) {
        if (ids == null || ids.isBlank()) {
            return List.of();
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return Long.valueOf(s);
                    } catch (NumberFormatException e) {
                        log.warn("[SuperFormInstanceTable] 跳过无效ID: {}", s);
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }
}
