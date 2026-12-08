package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabTopicBo;
import org.flowengine.app.web.domain.vo.NewtabTopicVo;
import org.flowengine.app.web.service.INewtabTopicService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 新标签页专题管理
 *
 */
@Slf4j
@Tag(name = "新标签页专题管理", description = "专题管理：创建、更新、删除、查询")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/topic")
public class NewtabTopicController {

    private final INewtabTopicService topicService;

    /**
     * 全局目录写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建专题", description = "创建新的专题")
    public R<Long> create(@Validated @RequestBody NewtabTopicBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护专题目录");
        }
        Long id = topicService.createTopic(bo);
        return R.ok("创建成功", id);
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新专题", description = "更新专题信息")
    public R<Void> update(@Validated @RequestBody NewtabTopicBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护专题目录");
        }
        boolean result = topicService.updateTopic(bo);
        return result ? R.ok("success") : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除专题", description = "删除指定专题")
    public R<Void> delete(@Parameter(description = "专题ID") @RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护专题目录");
        }
        boolean result = topicService.deleteTopic(id);
        return result ? R.ok("success") : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取专题详情", description = "根据ID获取专题详情")
    public R<NewtabTopicVo> get(@Parameter(description = "专题ID") @RequestParam Long id) {
        NewtabTopicVo vo = topicService.getTopicById(id);
        return vo != null ? R.ok(vo) : R.fail("专题不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询专题", description = "分页查询专题列表")
    public R<PageResult<NewtabTopicVo>> page(NewtabTopicBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<NewtabTopicVo> list = topicService.queryPage(bo);
        PageResult<NewtabTopicVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        int pageNum = bo.getPageNum();
        int pageSize = bo.getPageSize();
        pageResult.setPageNo(pageNum);
        pageResult.setPageSize(pageSize);
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取专题列表", description = "获取所有专题列表")
    public R<List<NewtabTopicVo>> list(@Parameter(description = "关键字") @RequestParam(required = false) String keyword) {
        List<NewtabTopicVo> list = topicService.queryList(keyword);
        return R.ok(list);
    }
}
