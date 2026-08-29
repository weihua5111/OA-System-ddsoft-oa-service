package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.MarketLibraryBo;
import org.flowengine.market.admin.domain.bo.MarketLibraryDocBo;
import org.flowengine.market.admin.domain.entity.MarketLibrary;
import org.flowengine.market.admin.domain.entity.MarketLibraryDoc;
import org.flowengine.market.admin.service.IMarketLibraryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 文库 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "文库管理", description = "文库管理")
@RestController
@RequestMapping("/market/library")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketLibraryController extends BaseController {

    private final IMarketLibraryService service;

    /**
     * 分页查询文库列表
     */
    @SaCheckPermission("market:library:list")
    @Operation(summary = "获取文库列表")
    @GetMapping("/list")
    public R<TableDataInfo<MarketLibrary>> list(MarketLibraryBo bo, PageQuery pageQuery) {
        IPage<MarketLibrary> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取文库详情
     */
    @SaCheckPermission("market:library:list")
    @Operation(summary = "获取文库详情")
    @GetMapping("/{id}")
    public R<MarketLibrary> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增文库
     */
    @SaCheckPermission("market:library:add")
    @Operation(summary = "新增文库")
    @Log(title = "文库管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody MarketLibraryBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改文库
     */
    @SaCheckPermission("market:library:edit")
    @Operation(summary = "修改文库")
    @Log(title = "文库管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody MarketLibraryBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除文库
     */
    @SaCheckPermission("market:library:remove")
    @Operation(summary = "删除文库")
    @Log(title = "文库管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 分页查询文档列表
     */
    @SaCheckPermission("market:library:list")
    @Operation(summary = "获取文档列表")
    @GetMapping("/{id}/doc/list")
    public R<TableDataInfo<MarketLibraryDoc>> docList(
            @PathVariable String id,
            MarketLibraryDocBo bo,
            PageQuery pageQuery) {
        IPage<MarketLibraryDoc> page = service.queryDocPageList(id, bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 上传文档
     */
    @SaCheckPermission("market:library:add")
    @Operation(summary = "上传文档")
    @Log(title = "文库管理", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/doc")
    public R<Void> addDoc(@PathVariable String id, @Validated @RequestBody MarketLibraryDocBo bo) {
        bo.setLibraryId(id);
        return toAjax(service.insertDoc(bo));
    }

    /**
     * 获取文档详情
     */
    @SaCheckPermission("market:library:list")
    @Operation(summary = "获取文档详情")
    @GetMapping("/doc/{docId}")
    public R<MarketLibraryDoc> docDetail(@PathVariable String docId) {
        return R.ok(service.getDocById(docId));
    }

    /**
     * 下载文档
     */
    @Operation(summary = "下载文档")
    @Log(title = "文库管理", businessType = BusinessType.UPDATE)
    @GetMapping("/doc/{docId}/download")
    public R<Void> download(@PathVariable String docId) {
        return toAjax(service.downloadDoc(docId));
    }
}
