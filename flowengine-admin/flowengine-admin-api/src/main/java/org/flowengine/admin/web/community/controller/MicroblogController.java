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
import org.flowengine.admin.application.community.service.IMicroblogService;
import org.flowengine.admin.application.community.vo.MicroblogCommentVO;
import org.flowengine.admin.application.community.vo.MicroblogVO;
import org.springframework.web.bind.annotation.*;

/**
 * 微博管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("feMicroblogController")
@RequestMapping("/fe/community/microblog")
@RequiredArgsConstructor
@Tag(name = "微博管理", description = "微博管理相关接口")
public class MicroblogController {

    private final IMicroblogService microblogService;

    @Operation(summary = "微博分页列表")
    @SaCheckLogin
    @PostMapping("/list")
    public R<IPage<MicroblogVO>> listPage(@RequestBody MicroblogQueryDTO dto) {
        Long userId = LoginHelper.getUserId();
        return R.ok(microblogService.listPage(dto, userId));
    }

    @Operation(summary = "获取微博详情")
    @SaCheckLogin
    @GetMapping("/{id}")
    public R<MicroblogVO> getDetail(@PathVariable Long id) {
        Long userId = LoginHelper.getUserId();
        return R.ok(microblogService.getDetail(id, userId));
    }

    @Operation(summary = "发微博")
    @SaCheckLogin
    @PostMapping
    public R<Long> publish(@Valid @RequestBody MicroblogCreateDTO dto) {
        return R.ok(microblogService.publish(dto));
    }

    @Operation(summary = "更新微博")
    @SaCheckLogin
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody MicroblogUpdateDTO dto) {
        return toAjax(microblogService.update(id, dto));
    }

    @Operation(summary = "删除微博")
    @SaCheckLogin
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(microblogService.delete(id));
    }

    @Operation(summary = "评论微博")
    @SaCheckLogin
    @PostMapping("/{id}/comment")
    public R<Long> comment(@PathVariable Long id, @Valid @RequestBody CommentCreateDTO dto) {
        return R.ok(microblogService.comment(id, dto));
    }

    @Operation(summary = "获取评论列表")
    @SaCheckLogin
    @GetMapping("/{id}/comments")
    public R<IPage<MicroblogCommentVO>> getCommentList(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(microblogService.getCommentList(id, pageNo, pageSize));
    }

    @Operation(summary = "点赞微博")
    @SaCheckLogin
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable Long id) {
        return toAjax(microblogService.like(id));
    }

    @Operation(summary = "取消点赞微博")
    @SaCheckLogin
    @DeleteMapping("/{id}/like")
    public R<Void> unlike(@PathVariable Long id) {
        return toAjax(microblogService.unlike(id));
    }

    @Operation(summary = "转发微博")
    @SaCheckLogin
    @PostMapping("/{id}/forward")
    public R<Long> forward(@PathVariable Long id, @RequestBody ForwardCreateDTO dto) {
        return R.ok(microblogService.forward(id, dto));
    }

    @Operation(summary = "我的微博")
    @SaCheckLogin
    @GetMapping("/my")
    public R<IPage<MicroblogVO>> getMyMicroblogs(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        MicroblogQueryDTO dto = new MicroblogQueryDTO();
        dto.setKeyword(keyword);
        dto.setStatus(status);
        dto.setPageNo(pageNo);
        dto.setPageSize(pageSize);
        return R.ok(microblogService.getMyMicroblogs(dto));
    }

    @Operation(summary = "关注动态")
    @SaCheckLogin
    @GetMapping("/follow")
    public R<IPage<MicroblogVO>> getFollowMicroblogs(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        MicroblogQueryDTO dto = new MicroblogQueryDTO();
        dto.setKeyword(keyword);
        dto.setPageNo(pageNo);
        dto.setPageSize(pageSize);
        return R.ok(microblogService.getFollowMicroblogs(dto));
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
