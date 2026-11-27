package org.flowengine.wiki.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.wiki.application.dto.SpaceCmd;
import org.flowengine.wiki.application.dto.SpaceVO;
import org.flowengine.wiki.application.service.SpaceApplicationService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 百科空间接口。
 * 20261127-chenweihua：Controller 零业务，只做「接收 → 转发 → 返回」；
 * 读端点只依赖登录态（全员可读），写端点统一挂 wiki:category:edit（空间属目录体系的一部分）。
 *
 * <p>路径参数 String 接收后经 {@link WikiIds} 还原（雪花 ID 超 JS 安全整数）；
 * 新增返回 R&lt;String&gt;——R.ok(String) 单参会把值放进 msg，必须用双参 ok(msg, data)。
 */
@RestController("wikiSpaceController")
@RequestMapping("/wiki/space")
@RequiredArgsConstructor
public class WikiSpaceController {

    private final SpaceApplicationService spaceApplicationService;

    /** 前台空间列表（只含启用空间，带已发布文档数） */
    @GetMapping("/list")
    public R<List<SpaceVO>> list() {
        return R.ok(spaceApplicationService.list(false));
    }

    /** 管理端空间列表（含停用），供百科管理页维护 */
    @SaCheckPermission("wiki:category:edit")
    @GetMapping("/admin/list")
    public R<List<SpaceVO>> adminList() {
        return R.ok(spaceApplicationService.list(true));
    }

    @GetMapping("/{id}")
    public R<SpaceVO> detail(@PathVariable String id) {
        return R.ok(spaceApplicationService.detail(WikiIds.require(id, "空间ID")));
    }

    @SaCheckPermission("wiki:category:edit")
    @PostMapping
    public R<String> create(@RequestBody SpaceCmd cmd) {
        Long id = spaceApplicationService.create(cmd, LoginHelper.getUserId());
        return R.ok("操作成功", String.valueOf(id));
    }

    @SaCheckPermission("wiki:category:edit")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable String id, @RequestBody SpaceCmd cmd) {
        spaceApplicationService.update(WikiIds.require(id, "空间ID"), cmd, LoginHelper.getUserId());
        return R.ok();
    }

    @SaCheckPermission("wiki:category:edit")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        spaceApplicationService.delete(WikiIds.require(id, "空间ID"));
        return R.ok();
    }
}
