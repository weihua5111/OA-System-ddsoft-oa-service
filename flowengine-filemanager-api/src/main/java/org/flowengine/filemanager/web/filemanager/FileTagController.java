package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FileTagService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileTag;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 08 文件标签字典端点（列表/新建/删除）。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/tag")
@Tag(name = "文件标签", description = "标签字典管理")
@SaCheckLogin
public class FileTagController {

    private final FileTagService tagService;

    public FileTagController(FileTagService tagService) {
        this.tagService = tagService;
    }

    @GetMapping("/list")
    @Operation(summary = "标签列表", description = "标签字典（含颜色）")
    public R<List<FileTag>> list() {
        return R.ok(tagService.list());
    }

    @PostMapping("/create")
    @Operation(summary = "新建标签", description = "标签名唯一")
    public R<FileTag> create(@RequestBody Map<String, String> body) {
        return R.ok(tagService.create(body.get("tagName"), body.get("color"), LoginHelper.getUserIdStr()));
    }

    @PostMapping("/delete")
    @Operation(summary = "删除标签", description = "仅删除字典项，文件上的标签串由调用方按需清理")
    public R<Boolean> delete(@RequestParam Long id) {
        if (!LoginHelper.isAdmin()) {
            return R.fail("仅管理员可删除标签");
        }
        tagService.delete(id);
        return R.ok(true);
    }
}