package org.flowengine.admin.web.community.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.service.ICollectedWorksService;
import org.flowengine.admin.application.community.vo.CollectedWorksItemVO;
import org.flowengine.admin.application.community.vo.CollectedWorksVO;
import org.springframework.web.bind.annotation.*;

/**
 * 作品集管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("feCollectedWorksController")
@RequestMapping("/fe/community/collected-works")
@RequiredArgsConstructor
@Tag(name = "作品集管理", description = "作品集管理相关接口")
public class CollectedWorksController {

    private final ICollectedWorksService collectedWorksService;

    @Operation(summary = "作品集分页列表")
    @SaCheckLogin
    @PostMapping("/list")
    public R<IPage<CollectedWorksVO>> listPage(@RequestBody CollectedWorksQueryDTO dto) {
        Long userId = LoginHelper.getUserId();
        return R.ok(collectedWorksService.listPage(dto, userId));
    }

    @Operation(summary = "获取作品集详情")
    @SaCheckLogin
    @GetMapping("/{id}")
    public R<CollectedWorksVO> getDetail(@PathVariable Long id) {
        Long userId = LoginHelper.getUserId();
        return R.ok(collectedWorksService.getDetail(id, userId));
    }

    @Operation(summary = "创建作品集")
    @SaCheckLogin
    @PostMapping
    public R<Long> create(@Valid @RequestBody CollectedWorksCreateDTO dto) {
        return R.ok(collectedWorksService.create(dto));
    }

    @Operation(summary = "更新作品集")
    @SaCheckLogin
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody CollectedWorksUpdateDTO dto) {
        return toAjax(collectedWorksService.update(id, dto));
    }

    @Operation(summary = "删除作品集")
    @SaCheckLogin
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(collectedWorksService.delete(id));
    }

    @Operation(summary = "添加作品")
    @SaCheckLogin
    @PostMapping("/{id}/item")
    public R<Long> addItem(@PathVariable Long id, @Valid @RequestBody CollectedWorksItemCreateDTO dto) {
        dto.setWorksId(id);
        return R.ok(collectedWorksService.addItem(dto));
    }

    @Operation(summary = "删除作品")
    @SaCheckLogin
    @DeleteMapping("/{id}/item/{itemId}")
    public R<Void> deleteItem(@PathVariable Long id, @PathVariable Long itemId) {
        return toAjax(collectedWorksService.deleteItem(id, itemId));
    }

    @Operation(summary = "获取作品列表")
    @SaCheckLogin
    @GetMapping("/{id}/items")
    public R<IPage<CollectedWorksItemVO>> getItemList(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "50") int pageSize) {
        return R.ok(collectedWorksService.getItemList(id, pageNo, pageSize));
    }

    @Operation(summary = "发布作品集")
    @SaCheckLogin
    @PostMapping("/{id}/publish")
    public R<Void> publish(@PathVariable Long id) {
        return toAjax(collectedWorksService.publish(id));
    }

    @Operation(summary = "取消发布作品集")
    @SaCheckLogin
    @PostMapping("/{id}/unpublish")
    public R<Void> unpublish(@PathVariable Long id) {
        return toAjax(collectedWorksService.unpublish(id));
    }

    @Operation(summary = "点赞作品集")
    @SaCheckLogin
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable Long id) {
        return toAjax(collectedWorksService.like(id));
    }

    @Operation(summary = "取消点赞作品集")
    @SaCheckLogin
    @DeleteMapping("/{id}/like")
    public R<Void> unlike(@PathVariable Long id) {
        return toAjax(collectedWorksService.unlike(id));
    }

    @Operation(summary = "收藏作品集")
    @SaCheckLogin
    @PostMapping("/{id}/collect")
    public R<Void> collect(@PathVariable Long id) {
        return toAjax(collectedWorksService.collect(id));
    }

    @Operation(summary = "取消收藏作品集")
    @SaCheckLogin
    @DeleteMapping("/{id}/collect")
    public R<Void> uncollect(@PathVariable Long id) {
        return toAjax(collectedWorksService.uncollect(id));
    }

    @Operation(summary = "我的作品集")
    @SaCheckLogin
    @GetMapping("/my")
    public R<IPage<CollectedWorksVO>> getMyWorks(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        CollectedWorksQueryDTO dto = new CollectedWorksQueryDTO();
        dto.setKeyword(keyword);
        dto.setCategory(category);
        dto.setStatus(status);
        dto.setPageNo(pageNo);
        dto.setPageSize(pageSize);
        return R.ok(collectedWorksService.getMyWorks(dto));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
