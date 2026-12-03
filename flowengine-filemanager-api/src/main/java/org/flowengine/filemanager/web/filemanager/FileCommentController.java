package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FileCommentService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileComment;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 07 文件评论端点（列表/发表/删除）。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/comment")
@Tag(name = "文件评论", description = "文件评论楼中楼 + @提及")
@SaCheckLogin
public class FileCommentController {

    private final FileCommentService commentService;

    public FileCommentController(FileCommentService commentService) {
        this.commentService = commentService;
    }

    @GetMapping("/list")
    @Operation(summary = "评论列表", description = "按文件查询评论（含回复）")
    public R<List<FileComment>> list(@RequestParam Long fileId) {
        return R.ok(commentService.list(fileId, LoginHelper.getUserIdStr()));
    }

    @PostMapping("/add")
    @Operation(summary = "发表评论", description = "支持楼中楼（parentId）与 @提及（atUsers）")
    public R<FileComment> add(@RequestBody Map<String, Object> body) {
        Long fileId = body.get("fileId") != null ? Long.valueOf(String.valueOf(body.get("fileId"))) : null;
        Long parentId = body.get("parentId") != null ? Long.valueOf(String.valueOf(body.get("parentId"))) : null;
        String content = body.get("content") != null ? String.valueOf(body.get("content")) : null;
        String atUsers = body.get("atUsers") != null ? String.valueOf(body.get("atUsers")) : null;
        if (fileId == null) {
            return R.fail("fileId 不能为空");
        }
        return R.ok(commentService.add(fileId, parentId, content, atUsers, LoginHelper.getUserIdStr()));
    }

    @PostMapping("/delete")
    @Operation(summary = "删除评论", description = "仅本人评论或文件所有者/管理员可删")
    public R<Boolean> delete(@RequestParam Long commentId) {
        commentService.delete(commentId, LoginHelper.getUserIdStr(), LoginHelper.isAdmin());
        return R.ok(true);
    }
}