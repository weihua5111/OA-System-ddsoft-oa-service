package org.flowengine.admin.web.admin;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.alibaba.excel.EasyExcel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.AppSaveDTO;
import org.flowengine.admin.application.business.service.AppService;
import org.flowengine.admin.application.vo.AppTreeVO;
import org.flowengine.admin.domain.model.business.entity.AppEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 应用系统管理 REST API
 *
 */
@Slf4j
@RestController("feSysAppController")
@RequiredArgsConstructor
@RequestMapping("/fe/sys/app")
@Tag(name = "应用系统管理", description = "应用系统管理相关接口")
public class AppController {

    private final AppService appService;

    @GetMapping("/sys/app/list")
    @SaCheckLogin
    @Operation(summary = "获取应用列表")
    public R<List<AppEntity>> list() {
        List<AppEntity> apps = appService.list();
        return R.ok(apps);
    }

    @GetMapping("/sys/app/{id}")
    @SaCheckLogin
    @Operation(summary = "获取应用详情")
    public R<AppEntity> getDetail(
            @Parameter(description = "应用ID") @PathVariable Long id) {
        AppEntity app = appService.getById(id);
        return R.ok(app);
    }

    @PostMapping("/sys/app")
    @SaCheckPermission("system:app:add")
    @Operation(summary = "创建应用")
    public R<AppEntity> create(@Validated @RequestBody AppSaveDTO dto) {
        AppEntity entity = dto.toEntity();
        boolean success = appService.saveApp(entity);
        if (success) {
            return R.ok(entity);
        }
        return R.fail("创建应用失败");
    }

    @PutMapping("/sys/app")
    @SaCheckPermission("system:app:edit")
    @Operation(summary = "更新应用")
    public R<AppEntity> update(@Validated @RequestBody AppSaveDTO dto) {
        AppEntity entity = dto.toEntity();
        boolean success = appService.saveApp(entity);
        if (success) {
            return R.ok(entity);
        }
        return R.fail("更新应用失败");
    }

    @DeleteMapping("/sys/app/{id}")
    @SaCheckPermission("system:app:remove")
    @Operation(summary = "删除应用")
    public R<Void> delete(
            @Parameter(description = "应用ID") @PathVariable Long id) {
        boolean success = appService.deleteApp(id);
        if (success) {
            return R.ok("success");
        }
        return R.fail("删除应用失败");
    }

    @PostMapping("/sys/app/{id}/enable")
    @SaCheckPermission("system:app:edit")
    @Operation(summary = "启用应用")
    public R<Void> enable(
            @Parameter(description = "应用ID") @PathVariable Long id) {
        boolean success = appService.enable(id);
        if (success) {
            return R.ok("success");
        }
        return R.fail("启用应用失败");
    }

    @PostMapping("/sys/app/{id}/disable")
    @SaCheckPermission("system:app:edit")
    @Operation(summary = "禁用应用")
    public R<Void> disable(
            @Parameter(description = "应用ID") @PathVariable Long id) {
        boolean success = appService.disable(id);
        if (success) {
            return R.ok("success");
        }
        return R.fail("禁用应用失败");
    }

    @GetMapping("/sys/app/tree")
    @SaCheckLogin
    @Operation(summary = "获取应用树")
    public R<List<AppTreeVO>> getTree() {
        List<AppTreeVO> tree = appService.getTree();
        return R.ok(tree);
    }

    @PostMapping("/sys/app/export")
    @SaCheckPermission("system:app:query")
    @Operation(summary = "导出应用配置")
    public void export(HttpServletResponse response) throws IOException {
        List<AppEntity> apps = appService.list();
        String fileName = URLEncoder.encode("应用配置", StandardCharsets.UTF_8).replaceAll("\\+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        response.setHeader("Content-disposition", "attachment;filename=" + fileName + ".xlsx");

        EasyExcel.write(response.getOutputStream(), AppEntity.class)
                .sheet("应用配置")
                .doWrite(apps);
    }
}