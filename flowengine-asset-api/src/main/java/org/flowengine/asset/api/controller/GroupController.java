package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.GroupSaveDTO;
import org.flowengine.asset.application.service.GroupAppService;
import org.flowengine.asset.application.vo.GroupVO;
import org.flowengine.asset.domain.model.query.GroupQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 资产组接口（3 端点）。
 */
@SaCheckLogin
@RestController("assetGroupController")
@RequestMapping("/asset/group")
@RequiredArgsConstructor
public class GroupController {

    private final GroupAppService groupAppService;

    @SaCheckPermission("asset:group:list")
    @GetMapping("/page")
    public R<PageResult<GroupVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                       @RequestParam(defaultValue = "20") int pageSize,
                                       @RequestParam(required = false) String keyword) {
        return R.ok(groupAppService.page(AssetContextFactory.current(), pageNum, pageSize,
                new GroupQuery(keyword, null)));
    }

    @SaCheckPermission("asset:group:add")
    @PostMapping
    public R<GroupVO> add(@RequestBody GroupSaveDTO dto) {
        return R.ok(groupAppService.add(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:group:edit")
    @PutMapping("/{id}")
    public R<GroupVO> update(@PathVariable String id, @RequestBody GroupSaveDTO dto) {
        return R.ok(groupAppService.update(AssetContextFactory.current(), id, dto));
    }
}
