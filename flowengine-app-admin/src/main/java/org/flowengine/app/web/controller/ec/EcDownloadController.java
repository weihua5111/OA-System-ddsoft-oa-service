package org.flowengine.app.web.controller.ec;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcDownloadBo;
import org.flowengine.app.web.domain.vo.EcDownloadVo;
import org.flowengine.app.web.service.IEcDownloadService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 下载记录管理
 * <p>路径 /ec/download，无统一前缀。</p>
 */
@Slf4j
@Tag(name = "下载记录管理", description = "下载：列表、新增、状态更新、删除、清空")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ec/download")
public class EcDownloadController {

    private final IEcDownloadService downloadService;

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询下载列表", description = "可按状态过滤")
    public R<List<EcDownloadVo>> list(
            @Parameter(description = "状态过滤：downloading/completed/failed") @RequestParam(required = false) String status) {
        return R.ok(downloadService.listByCurrentUser(status));
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "新增下载记录")
    public R<Void> create(@Valid @RequestBody EcDownloadBo bo) {
        return downloadService.add(bo) ? R.ok() : R.fail("新增失败");
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新下载记录", description = "增量更新 status/progress")
    // 不加 @Valid：契约允许仅传 id+status+progress 的部分更新
    public R<Void> update(@RequestBody EcDownloadBo bo) {
        return downloadService.update(bo) ? R.ok() : R.fail("更新失败，记录不存在或无权限");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除下载记录")
    public R<Void> delete(@Parameter(description = "记录ID") @RequestParam Long id) {
        return downloadService.delete(id) ? R.ok() : R.fail("删除失败，记录不存在");
    }

    @SaCheckLogin
    @DeleteMapping("/clear")
    @Operation(summary = "清空下载记录")
    public R<Void> clear() {
        return downloadService.clear() ? R.ok() : R.fail("清空失败");
    }
}
