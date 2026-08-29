package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.OaProductCategoryBo;
import org.flowengine.market.admin.domain.entity.OaProductCategory;
import org.flowengine.market.admin.domain.vo.OaProductCategoryVo;
import org.flowengine.market.admin.service.IOaProductCategoryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 产品分类 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品分类管理", description = "产品分类管理")
@RestController
@RequestMapping("/market/product/category")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductCategoryController extends BaseController {

    private final IOaProductCategoryService service;

    /**
     * 分页查询分类列表
     */
    @SaCheckPermission("market:product:category:list")
    @Operation(summary = "获取分类列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProductCategory>> list(OaProductCategoryBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductCategory> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取所有分类列表(树形)
     * 对应前端: /market/product/category/tree
     */
    @SaCheckPermission("market:product:category:list")
    @Operation(summary = "获取分类树形列表")
    @GetMapping("/tree")
    public R<List<Map<String, Object>>> treeList() {
        List<OaProductCategoryVo> voList = service.queryTreeList();
        // 转换为前端需要的格式 {id, name, parentId, children}
        List<Map<String, Object>> result = voList.stream().map(this::convertToMap).toList();
        return R.ok(result);
    }

    /**
     * 转换VO为Map格式，兼容前端 ProductCategory 类型
     */
    private Map<String, Object> convertToMap(OaProductCategoryVo vo) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", vo.getId());
        map.put("name", vo.getCategoryName());
        map.put("parentId", vo.getParentId());
        map.put("sort", vo.getSort());
        map.put("status", vo.getStatus());
        map.put("remark", vo.getDescription());
        map.put("createTime", vo.getCreateTime());
        map.put("updateTime", vo.getUpdateTime());
        if (vo.getChildren() != null && !vo.getChildren().isEmpty()) {
            map.put("children", vo.getChildren().stream().map(this::convertToMap).toList());
        }
        return map;
    }

    /**
     * 获取分类详情
     */
    @SaCheckPermission("market:product:category:list")
    @Operation(summary = "获取分类详情")
    @GetMapping("/{id}")
    public R<OaProductCategory> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增分类
     * 对应前端: /market/product/category (POST)
     */
    @SaCheckPermission("market:product:category:add")
    @Operation(summary = "新增分类")
    @Log(title = "产品分类管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductCategoryBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改分类
     * 对应前端: /market/product/category (PUT)
     */
    @SaCheckPermission("market:product:category:edit")
    @Operation(summary = "修改分类")
    @Log(title = "产品分类管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<Void> edit(@Validated @RequestBody OaProductCategoryBo bo) {
        return toAjax(service.update(bo));
    }

    /**
     * 删除分类
     */
    @SaCheckPermission("market:product:category:remove")
    @Operation(summary = "删除分类")
    @Log(title = "产品分类管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }
}
