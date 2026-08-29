package org.flowengine.web.topology;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.topology.dto.*;
import org.flowengine.application.topology.service.TopologyApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260417-拓扑图管理接口
 * 迁移自 jeespring-topology/TopologyController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/topology")
@Tag(name = "拓扑图管理", description = "拓扑图上传、分享、权限管理")
public class TopologyController {

    private final TopologyApplicationService topologyService;

    /**
     * 20260417-分页查询拓扑图列表
     */
    @PostMapping("/findPage")
    @Operation(summary = "分页查询拓扑图列表", description = "支持按名称、类型、状态筛选")
    public R<Map<String, Object>> findPage(@RequestBody TopologyQueryDTO query) {
        try {
            Map<String, Object> result = topologyService.queryTopologyPage(query);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询拓扑图列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260417-保存拓扑图（新增或更新）
     */
    @PostMapping("/save")
    @Operation(summary = "保存拓扑图", description = "新增或更新拓扑图信息")
    public R<Long> save(@Validated @RequestBody TopologySaveDTO dto) {
        try {
            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            Long result = topologyService.saveTopology(dto, userId, userName);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("保存拓扑图失败-参数错误", e);
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("保存拓扑图失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260417-获取拓扑图详情
     */
    @GetMapping("/getById")
    @Operation(summary = "获取拓扑图详情", description = "根据ID获取拓扑图详细信息")
    public R<TopologyVO> getById(@Parameter(description = "拓扑图ID") @RequestParam Long id) {
        try {
            TopologyVO result = topologyService.getTopologyById(id);
            if (result != null) {
                return R.ok(result);
            } else {
                return R.fail("拓扑图不存在");
            }
        } catch (Exception e) {
            log.error("获取拓扑图详情失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260417-删除拓扑图
     */
    @DeleteMapping("/delete")
    @Operation(summary = "删除拓扑图", description = "支持批量删除")
    public R<Void> delete(@Parameter(description = "拓扑图ID，多个用逗号分隔") @RequestParam Long[] ids) {
        try {
            boolean result = topologyService.deleteTopology(ids);
            if (result) {
                return R.ok();
            } else {
                return R.fail("删除失败");
            }
        } catch (Exception e) {
            log.error("删除拓扑图失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 20260417-增加查看次数
     */
    @GetMapping("/addLookCount/{id}")
    @Operation(summary = "增加查看次数", description = "每次打开详情页面时调用")
    public R<Void> addLookCount(@PathVariable Long id) {
        try {
            topologyService.incrementLookCount(id);
            return R.ok();
        } catch (Exception e) {
            log.error("增加查看次数失败", e);
            return R.fail("操作失败");
        }
    }

    /**
     * 20260417-添加收藏
     */
    @GetMapping("/addFavorite/{topologyId}")
    @Operation(summary = "添加收藏", description = "收藏拓扑图")
    public R<Void> addFavorite(@PathVariable Long topologyId) {
        try {
            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            topologyService.addFavorite(topologyId, userId, userName);
            return R.ok();
        } catch (Exception e) {
            log.error("添加收藏失败", e);
            return R.fail("操作失败：" + e.getMessage());
        }
    }

    /**
     * 20260417-取消收藏
     */
    @GetMapping("/removeFavorite/{topologyId}")
    @Operation(summary = "取消收藏", description = "取消收藏拓扑图")
    public R<Void> removeFavorite(@PathVariable Long topologyId) {
        try {
            Long userId = LoginHelper.getUserId();
            boolean result = topologyService.removeFavorite(topologyId, userId);
            return result ? R.ok() : R.fail("取消失败");
        } catch (Exception e) {
            log.error("取消收藏失败", e);
            return R.fail("操作失败");
        }
    }

    /**
     * 20260417-获取收藏用户列表
     */
    @GetMapping("/getFavoriteUsers/{topologyId}")
    @Operation(summary = "获取收藏用户列表", description = "查看谁收藏了该拓扑图")
    public R<List<MemberDTO>> getFavoriteUsers(@PathVariable Long topologyId) {
        try {
            List<MemberDTO> result = topologyService.getFavoriteUsers(topologyId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取收藏用户列表失败", e);
            return R.fail("查询失败");
        }
    }

    /**
     * 20260417-获取分享链接
     */
    @GetMapping("/getShareUrl/{topologyId}")
    @Operation(summary = "获取分享链接", description = "生成不同权限级别的分享链接")
    public R<ShareUrlVO> getShareUrl(
            @PathVariable Long topologyId,
            @Parameter(description = "基础URL") @RequestParam(required = false, defaultValue = "/topology/view") String baseUrl) {
        try {
            ShareUrlVO result = topologyService.generateShareUrl(topologyId, baseUrl);
            return R.ok(result);
        } catch (IllegalArgumentException e) {
            log.warn("获取分享链接失败", e);
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("获取分享链接失败", e);
            return R.fail("获取失败");
        }
    }

    /**
     * 20260417-条件查询拓扑图
     */
    @PostMapping("/findByCondition")
    @Operation(summary = "条件查询拓扑图", description = "根据名称、类型、状态组合查询")
    public R<List<TopologyVO>> findByCondition(
            @Parameter(description = "拓扑图名称") @RequestParam(required = false) String topologyName,
            @Parameter(description = "类型，多个用逗号分隔") @RequestParam(required = false) String types,
            @Parameter(description = "状态，多个用逗号分隔") @RequestParam(required = false) String statuses) {
        try {
            String[] typeArray = types != null && !types.isEmpty() ? types.split(",") : null;
            String[] statusArray = statuses != null && !statuses.isEmpty() ? statuses.split(",") : null;
            List<TopologyVO> result = topologyService.findByCondition(topologyName, typeArray, statusArray);
            return R.ok(result);
        } catch (Exception e) {
            log.error("条件查询失败", e);
            return R.fail("查询失败");
        }
    }
}