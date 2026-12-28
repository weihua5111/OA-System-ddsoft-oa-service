package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.AppAdminClassifySaveDTO;
import org.flowengine.admin.application.vo.AppAdminClassifyTreeVO;
import org.flowengine.admin.domain.model.business.entity.AppAdminClassifyEntity;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.app.port.AppAdminActionPort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * /app-admin 独立应用分类控制器。
 *
 * <p>端点与 /sys/appClassify/* 完全隔离，读写 sys_app_admin_classify。
 * 写操作沿用 sys:appClassify:add / :remove 权限点，避免为同一页面再配一套菜单权限。
 *
 * <p>双轨同源（APP-ADMIN）：读写全部委托 {@link AppAdminActionPort}
 * （与 Action Gateway 的 app.classify.* Action 共用同一领域端口与确定性应用服务），
 * 保持原 URL、权限注解、DTO 与返回体兼容。
 */
@Slf4j
@Validated
@RestController
@RequiredArgsConstructor
@Tag(name = "应用管理-应用分类", description = "/app-admin 独立应用分类增删改查")
@RequestMapping("/sys/appAdminClassify")
public class AppAdminClassifyController {

    private final AppAdminActionPort appAdminActionPort;
    private final ObjectMapper objectMapper;

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "分类平铺列表")
    public R<List<AppAdminClassifyEntity>> list() {
        return R.ok(items(appAdminActionPort.listClassifies()));
    }

    @SaCheckLogin
    @PostMapping("/getTree")
    @Operation(summary = "分类树形列表")
    public R<List<AppAdminClassifyTreeVO>> getTree() {
        return R.ok(items(appAdminActionPort.getClassifyTree()));
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "分类详情")
    public R<AppAdminClassifyEntity> get(@RequestParam Long id) {
        Map<String, Object> result = appAdminActionPort.getClassify(id);
        Object item = result == null ? null : result.get("item");
        AppAdminClassifyEntity entity = item instanceof AppAdminClassifyEntity e ? e : null;
        return R.ok(entity);
    }

    @SaCheckLogin
    @GetMapping("/getListByIds")
    @Operation(summary = "按ID列表查询分类")
    public R<List<AppAdminClassifyEntity>> getListByIds(@RequestParam List<Long> ids) {
        return R.ok(items(appAdminActionPort.listClassifiesByIds(ids)));
    }

    @SaCheckPermission("sys:appClassify:add")
    @PostMapping("/save")
    @Operation(summary = "新增或保存分类")
    public R<Void> save(@Validated @RequestBody AppAdminClassifySaveDTO dto) {
        Map<String, Object> payload = objectMapper.convertValue(dto,
                new TypeReference<Map<String, Object>>() { });
        appAdminActionPort.saveClassify(payload, null, false);
        return R.ok();
    }

    @SaCheckPermission("sys:appClassify:remove")
    @PostMapping("/del")
    @Operation(summary = "删除分类")
    public R<Void> delete(@RequestParam Long id) {
        Map<String, Object> result = appAdminActionPort.deleteClassify(id, null, false);
        return result != null && Boolean.TRUE.equals(result.get("deleted"))
                ? R.ok() : R.fail("分类不存在或无法删除");
    }

    @SaCheckPermission("sys:appClassify:remove")
    @PostMapping("/delBatch")
    @Operation(summary = "批量删除分类")
    public R<Void> deleteBatch(@RequestBody List<Long> ids) {
        Map<String, Object> result = appAdminActionPort.deleteClassifies(ids, null, false);
        return result != null && Boolean.TRUE.equals(result.get("deleted"))
                ? R.ok() : R.fail("分类不存在或无法删除");
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> items(Map<String, Object> result) {
        Object value = result == null ? null : result.get("items");
        return value instanceof List<?> list ? (List<T>) list : List.of();
    }
}
