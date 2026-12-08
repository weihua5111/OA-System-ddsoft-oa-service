package org.flowengine.app.web.controller.ec;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcBookmarkBo;
import org.flowengine.app.web.domain.vo.EcBookmarkVo;
import org.flowengine.app.web.service.IEcBookmarkService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 书签管理
 * <p>路径 /ec/bookmark，无统一前缀，前端 baseURL 直接挂根路径。</p>
 */
@Slf4j
@Tag(name = "书签管理", description = "浏览器书签：查询、新增、更新、删除、排序")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ec/bookmark")
public class EcBookmarkController {

    private final IEcBookmarkService bookmarkService;

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询书签列表", description = "按排序号升序返回当前用户书签")
    public R<List<EcBookmarkVo>> list() {
        return R.ok(bookmarkService.listByCurrentUser());
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "新增书签")
    public R<Void> create(@Valid @RequestBody EcBookmarkBo bo) {
        return bookmarkService.add(bo) ? R.ok("success") : R.fail("新增失败，该书签可能已存在");
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新书签")
    // 不加 @Valid：契约允许仅传 id+部分字段的增量更新，@NotBlank url 会误杀合法请求
    public R<Void> update(@RequestBody EcBookmarkBo bo) {
        return bookmarkService.update(bo) ? R.ok("success") : R.fail("更新失败，书签不存在或无权限");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除书签")
    public R<Void> delete(@Parameter(description = "书签ID") @RequestParam Long id) {
        return bookmarkService.delete(id) ? R.ok("success") : R.fail("删除失败，书签不存在");
    }

    @SaCheckLogin
    @DeleteMapping("/clear")
    @Operation(summary = "清空书签")
    public R<Void> clear() {
        return bookmarkService.clear() ? R.ok("success") : R.fail("清空失败");
    }

    @SaCheckLogin
    @PutMapping("/update-sort")
    @Operation(summary = "更新排序", description = "按传入顺序重排 sortNo")
    public R<Void> updateSort(@RequestBody List<Long> ids) {
        return bookmarkService.updateSort(ids) ? R.ok("success") : R.fail("排序失败");
    }
}
