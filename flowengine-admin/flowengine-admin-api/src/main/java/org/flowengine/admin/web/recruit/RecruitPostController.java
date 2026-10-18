package org.flowengine.admin.web.recruit;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.recruit.dto.RecruitPostQueryDTO;
import org.flowengine.admin.application.recruit.dto.RecruitPostSaveDTO;
import org.flowengine.admin.application.recruit.service.RecruitPostService;
import org.flowengine.admin.domain.model.recruit.entity.RecruitPostEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 招聘管理REST API - 招聘信息
 *
 * @author 陈伟华
 * <p>
 * 20261017-安全整改（F-10）：写操作补 recruit:post:* 权限码；
 * 公开招聘的只读端点用 @SaIgnore 显式放行（原注释声明的“无需登录”此前并未落地）。
 */
@Slf4j
@RestController("feRecruitPostController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/recruit/post")
@Tag(name = "招聘管理 - 招聘信息", description = "招聘信息管理相关接口")
public class RecruitPostController {

    private final RecruitPostService recruitPostService;

    @SaCheckPermission("recruit:post:query")
    @GetMapping("/list")
    @Operation(summary = "获取招聘信息列表")
    public R<IPage<RecruitPostEntity>> list(RecruitPostQueryDTO query) {
        IPage<RecruitPostEntity> page = recruitPostService.page(query);
        return R.ok(page);
    }

    @SaIgnore
    @GetMapping("/public/list")
    @Operation(summary = "获取公开招聘信息列表（无需登录）")
    public R<IPage<RecruitPostEntity>> publicList(RecruitPostQueryDTO query) {
        IPage<RecruitPostEntity> page = recruitPostService.getPublicPage(query);
        return R.ok(page);
    }

    @GetMapping("/hot")
    @Operation(summary = "获取热门招聘信息")
    public R<List<RecruitPostEntity>> hotList(
            @Parameter(description = "返回数量") @RequestParam(required = false, defaultValue = "10") Integer limit) {
        List<RecruitPostEntity> list = recruitPostService.getHotList(limit);
        return R.ok(list);
    }

    @SaCheckPermission("recruit:post:query")
    @GetMapping("/{id}")
    @Operation(summary = "获取招聘信息详情")
    public R<RecruitPostEntity> detail(
            @Parameter(description = "招聘信息ID") @PathVariable Long id) {
        RecruitPostEntity post = recruitPostService.getById(id);
        return R.ok(post);
    }

    @SaIgnore
    @GetMapping("/public/{id}")
    @Operation(summary = "获取公开招聘信息详情（无需登录）")
    public R<RecruitPostEntity> publicDetail(
            @Parameter(description = "招聘信息ID") @PathVariable Long id) {
        RecruitPostEntity post = recruitPostService.getPublicById(id);
        return R.ok(post);
    }

    @SaCheckPermission("recruit:post:add")
    @PostMapping
    @Operation(summary = "新增招聘信息")
    public R<RecruitPostEntity> create(@Validated @RequestBody RecruitPostSaveDTO dto) {
        RecruitPostEntity post = recruitPostService.create(dto);
        return R.ok(post);
    }

    @SaCheckPermission("recruit:post:edit")
    @PutMapping
    @Operation(summary = "更新招聘信息")
    public R<RecruitPostEntity> update(@Validated @RequestBody RecruitPostSaveDTO dto) {
        RecruitPostEntity post = recruitPostService.update(dto);
        return R.ok(post);
    }

    @SaCheckPermission("recruit:post:remove")
    @DeleteMapping("/{id}")
    @Operation(summary = "删除招聘信息")
    public R<Void> delete(
            @Parameter(description = "招聘信息ID") @PathVariable Long id) {
        recruitPostService.delete(id);
        return R.ok();
    }

    @SaCheckPermission("recruit:post:remove")
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除招聘信息")
    public R<Integer> deleteBatch(
            @Parameter(description = "招聘信息ID，多个用逗号分隔") @RequestParam String ids) {
        int count = recruitPostService.deleteBatch(ids);
        return R.ok(count);
    }

    @SaCheckPermission("recruit:post:edit")
    @PutMapping("/{id}/status")
    @Operation(summary = "更新招聘信息状态")
    public R<Void> updateStatus(
            @Parameter(description = "招聘信息ID") @PathVariable Long id,
            @Parameter(description = "状态") @RequestParam String status) {
        recruitPostService.updateStatus(id, status);
        return R.ok();
    }
}
