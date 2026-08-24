package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabQuickAppBo;
import org.flowengine.app.web.domain.vo.NewtabQuickAppVo;
import org.flowengine.app.web.service.INewtabQuickAppService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 快捷应用Controller
 * 20260515-陈伟华-快捷应用管理接口
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Tag(name = "快捷应用管理", description = "快捷应用：查询、添加、删除、排序")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/quick-app")
public class NewtabQuickAppController {

    private final INewtabQuickAppService quickAppService;

    /**
     * 查询当前用户的快捷应用列表
     * 20260515-陈伟华-按排序号升序返回
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询快捷应用列表", description = "查询当前用户的快捷应用")
    public R<List<NewtabQuickAppVo>> list(
            @Parameter(description = "来源:pc/mobile") @RequestParam(required = false, defaultValue = "pc") String source) {
        List<NewtabQuickAppVo> list = quickAppService.listByCurrentUser(source);
        return R.ok(list);
    }

    /**
     * 批量保存快捷应用
     * 20260515-陈伟华-先删除旧数据，再批量插入新数据
     */
    @SaCheckLogin
    @PostMapping("/batch-save")
    @Operation(summary = "批量保存快捷应用", description = "支持拖拽排序后批量保存")
    public R<Void> batchSave(
            @Valid @RequestBody List<NewtabQuickAppBo> list,
            @Parameter(description = "来源:pc/mobile") @RequestParam(required = false, defaultValue = "pc") String source) {
        boolean result = quickAppService.batchSave(list, source);
        return result ? R.ok() : R.fail("保存失败");
    }

    /**
     * 添加快捷应用
     * 20260515-陈伟华-添加单个快捷应用
     */
    @SaCheckLogin
    @PostMapping("/add")
    @Operation(summary = "添加快捷应用", description = "添加单个快捷应用")
    public R<Void> add(@Valid @RequestBody NewtabQuickAppBo bo) {
        boolean result = quickAppService.add(bo);
        return result ? R.ok() : R.fail("添加失败");
    }

    /**
     * 删除快捷应用
     * 20260515-陈伟华-从快捷栏移除应用
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除快捷应用", description = "从快捷栏移除应用")
    public R<Void> delete(
            @Parameter(description = "快捷应用ID") @RequestParam Long id) {
        boolean result = quickAppService.delete(id);
        return result ? R.ok() : R.fail("删除失败");
    }

    /**
     * 更新排序
     * 20260515-陈伟华-拖拽排序后更新
     */
    @SaCheckLogin
    @PutMapping("/update-sort")
    @Operation(summary = "更新排序", description = "拖拽排序后更新")
    public R<Void> updateSort(@Valid @RequestBody List<NewtabQuickAppBo> list) {
        boolean result = quickAppService.updateSort(list);
        return result ? R.ok() : R.fail("更新失败");
    }
}
