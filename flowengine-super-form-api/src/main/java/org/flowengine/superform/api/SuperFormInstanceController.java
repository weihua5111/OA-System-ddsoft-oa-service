package org.flowengine.superform.api;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.superform.application.SuperFormInstanceApplicationService;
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
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 超级表单实例 REST 接口
 * <p>
 * 一个超级表单实例 = 一份配置造出来的实际数据。实例的增删改查在本接口，
 * 超级表格的行级增删改查在 SuperFormInstanceTableController，
 * 四类业务 tab 的增删改查在 SuperFormInstanceRecordController。
 * <p>
 * ID 安全：路径参数统一用 String 接收再转 Long——雪花 ID 用 Number 必然丢失精度。
 *
 * 新增超级表单实例接口。
 * 权限：暂未挂 @SaCheckPermission——权限点需由 sys_menu 种子数据登记后方可拦截，
 * 先行放开以保证接口可联调；生产环境应补充 superform:instance:* 权限码并分配角色。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/superform/instance")
@SaCheckLogin
public class SuperFormInstanceController {

    private final SuperFormInstanceApplicationService instanceService;

    /**
     * 分页查询实例列表
     * <p>
     * 支持字段级搜索：形如 {@code search_f_xxx} 的参数表示对该物理列做模糊匹配，
     * 多个条件之间是 AND；列名只认 list-meta 返回过的列，其余一律忽略。
     */
    @GetMapping("/list")
    public R<TableDataInfo<Map<String, Object>>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Long configId,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) String view,
            @RequestParam Map<String, String> params) {
        IPage<Map<String, Object>> page = instanceService.selectPage(pageNum, pageSize, configId, title, params, view);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 列表页的列与搜索项定义
     * <p>
     * 前端据此渲染表格列与搜索表单：prop 是物理列名，label 是配置里存的控件标题。
     */
    @GetMapping("/list-meta")
    public R<Map<String, Object>> listMeta(@RequestParam Long configId) {
        return R.ok(instanceService.listMeta(configId));
    }

    /**
     * 刷新物理表列名缓存
     * <p>
     * 列名带 5 分钟缓存（省 pg_catalog 查询），
     * 表单新增字段后点一下「刷新字段」即可立刻看到新列。
     *
     * @param configId 配置 ID
     * @return 刷新后的列与搜索项定义
     */
    @PostMapping("/refresh-columns")
    public R<Map<String, Object>> refreshColumns(@RequestParam Long configId) {
        return R.ok(instanceService.refreshColumns(configId));
    }

    /**
     * 实例详情（含配置、主表表单内容与数据、tab 定义、关联记录）
     */
    @GetMapping("/{id}")
    public R<Map<String, Object>> getInfo(@PathVariable String id) {
        Long longId = parseIdSafely(id);
        if (longId == null) {
            log.warn("[SuperFormInstance] 无效的实例ID格式: {}", id);
            return R.fail("实例ID格式错误");
        }
        return R.ok(instanceService.detail(longId));
    }

    /**
     * 新建实例
     * <p>
     * 请求体：{configId, mainFormData:{}, tabRecords:[{bizType,bizId}]}
     */
    @PostMapping
    public R<String> add(@RequestBody Map<String, Object> body) {
        if (body == null) {
            return R.fail("请求体不能为空");
        }
        Long configId = toLong(body.get("configId"));
        if (configId == null) {
            return R.fail("请选择超级表单配置");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> mainFormData = (Map<String, Object>) body.get("mainFormData");
        @SuppressWarnings("unchecked")
        List<Map<String, String>> tabRecords = (List<Map<String, String>>) body.get("tabRecords");
        Long id = instanceService.insert(configId, mainFormData, tabRecords);
        // 用双参重载：R.ok(String) 是「只设 msg、不带 data」的那个重载，
        // 直接 R.ok(id) 会把 id 塞进 msg、data 变 null，前端拿不到新实例 ID。
        return R.ok("创建成功", String.valueOf(id));
    }

    /**
     * 修改实例（主表表单数据与标题）
     */
    @PutMapping
    public R<Void> edit(@RequestBody Map<String, Object> body) {
        if (body == null) {
            return R.fail("请求体不能为空");
        }
        Long id = toLong(body.get("id"));
        if (id == null) {
            return R.fail("实例ID不能为空");
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> mainFormData = (Map<String, Object>) body.get("mainFormData");
        instanceService.update(id, mainFormData);
        return R.ok();
    }

    /**
     * 批量删除实例（逗号分隔的 ID 字符串）
     */
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        List<Long> idList = parseIdListSafely(ids);
        if (idList.isEmpty()) {
            log.warn("[SuperFormInstance] 批量删除时ID列表为空: {}", ids);
            return R.fail("请选择要删除的实例");
        }
        instanceService.deleteByIds(idList);
        return R.ok();
    }

    // ===================== 私有工具方法 =====================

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

    /** 安全解析逗号分隔的 String ID 列表为 List&lt;Long&gt; */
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
                        log.warn("[SuperFormInstance] 跳过无效ID: {}", s);
                        return null;
                    }
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    /** 从请求体里取 Long 值（前端可能传字符串或数字） */
    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
