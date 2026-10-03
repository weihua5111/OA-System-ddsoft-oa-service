/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckPermission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.log.annotation.Log
 *  org.flowengine.common.log.enums.BusinessType
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.community.application.testpaper.dto.TestpaperQueryDTO;
import org.flowengine.community.application.testpaper.dto.TestpaperSaveDTO;
import org.flowengine.community.application.testpaper.dto.WarehouseQueryDTO;
import org.flowengine.community.application.testpaper.dto.WarehouseSaveDTO;
import org.flowengine.community.application.testpaper.service.TestpaperService;
import org.flowengine.community.application.testpaper.service.TestpaperWarehouseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;

@RestController
@RequestMapping(value={"/fe/edu-c/admin/testpaper"})
@Tag(name="\u8bd5\u5377\u7ba1\u7406", description="\u8bd5\u5377\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class TestpaperAdminController {
    private static final Logger log = LoggerFactory.getLogger(TestpaperAdminController.class);
    private final TestpaperService testpaperService;
    private final TestpaperWarehouseService warehouseService;

    @GetMapping(value={"/list"})
    @SaCheckPermission(value={"testpaper:testpaper:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u8bd5\u5377\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u8bd5\u5377\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u72b6\u6001\u7b5b\u9009")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer state, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Testpaper] \u5206\u9875\u67e5\u8be2\u8bd5\u5377\u5217\u8868, keyword={}, state={}", (Object)keyword, (Object)state);
        TestpaperQueryDTO query = new TestpaperQueryDTO(keyword, state, pageNo, pageSize);
        return R.ok(this.testpaperService.findTestpaperPage(query));
    }

    @GetMapping(value={"/{id}"})
    @SaCheckPermission(value={"testpaper:testpaper:query"})
    @Operation(summary="\u83b7\u53d6\u8bd5\u5377\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u8bd5\u5377\u8be6\u60c5\uff0c\u5305\u542b\u9898\u76ee\u4fe1\u606f")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Admin-Testpaper] \u83b7\u53d6\u8bd5\u5377\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.testpaperService.editTestpaper(id, "1"));
    }

    @PostMapping
    @SaCheckPermission(value={"testpaper:testpaper:add"})
    @Operation(summary="\u521b\u5efa\u8bd5\u5377", description="\u521b\u5efa\u65b0\u8bd5\u5377\uff0c\u5305\u542b\u9898\u76ee\u914d\u7f6e")
    @Log(title="\u8bd5\u5377\u7ba1\u7406", businessType=BusinessType.INSERT)
    public R<?> add(@Validated @RequestBody TestpaperSaveDTO dto) {
        log.info("[Admin-Testpaper] \u521b\u5efa\u8bd5\u5377, title={}", (Object)dto.getTitle());
        return R.ok((Object)this.testpaperService.saveTestpaper(dto, "1", "\u7ba1\u7406\u5458"));
    }

    @PutMapping(value={"/{id}"})
    @SaCheckPermission(value={"testpaper:testpaper:edit"})
    @Operation(summary="\u4fee\u6539\u8bd5\u5377", description="\u4fee\u6539\u8bd5\u5377\u4fe1\u606f\u548c\u9898\u76ee\u914d\u7f6e")
    @Log(title="\u8bd5\u5377\u7ba1\u7406", businessType=BusinessType.UPDATE)
    public R<?> update(@PathVariable Long id, @Validated @RequestBody TestpaperSaveDTO dto) {
        log.info("[Admin-Testpaper] \u4fee\u6539\u8bd5\u5377, id={}", (Object)id);
        dto.setId(id);
        this.testpaperService.saveTestpaper(dto, "1", "\u7ba1\u7406\u5458");
        return R.ok();
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckPermission(value={"testpaper:testpaper:remove"})
    @Operation(summary="\u5220\u9664\u8bd5\u5377", description="\u5220\u9664\u8bd5\u5377")
    @Log(title="\u8bd5\u5377\u7ba1\u7406", businessType=BusinessType.DELETE)
    public R<?> delete(@PathVariable Long id) {
        log.info("[Admin-Testpaper] \u5220\u9664\u8bd5\u5377, id={}", (Object)id);
        this.testpaperService.deleteTestpaper(id, "1");
        return R.ok();
    }

    @PostMapping(value={"/{id}/publish"})
    @SaCheckPermission(value={"testpaper:testpaper:edit"})
    @Operation(summary="\u53d1\u5e03\u8bd5\u5377", description="\u53d1\u5e03\u8bd5\u5377")
    @Log(title="\u8bd5\u5377\u7ba1\u7406", businessType=BusinessType.UPDATE)
    public R<?> publish(@PathVariable Long id) {
        log.info("[Admin-Testpaper] \u53d1\u5e03\u8bd5\u5377, id={}", (Object)id);
        this.testpaperService.publishTestpaper(id, "1");
        return R.ok();
    }

    @PostMapping(value={"/{id}/close"})
    @SaCheckPermission(value={"testpaper:testpaper:edit"})
    @Operation(summary="\u5173\u95ed\u8bd5\u5377", description="\u5173\u95ed\u8bd5\u5377")
    @Log(title="\u8bd5\u5377\u7ba1\u7406", businessType=BusinessType.UPDATE)
    public R<?> close(@PathVariable Long id) {
        log.info("[Admin-Testpaper] \u5173\u95ed\u8bd5\u5377, id={}", (Object)id);
        this.testpaperService.closeTestpaper(id, "1");
        return R.ok();
    }

    @GetMapping(value={"/{id}/statistics"})
    @SaCheckPermission(value={"testpaper:testpaper:query"})
    @Operation(summary="\u83b7\u53d6\u8bd5\u5377\u7edf\u8ba1", description="\u83b7\u53d6\u8bd5\u5377\u7edf\u8ba1\u7ed3\u679c")
    public R<?> statistics(@PathVariable Long id) {
        log.info("[Admin-Testpaper] \u83b7\u53d6\u8bd5\u5377\u7edf\u8ba1, id={}", (Object)id);
        return R.ok((Object)this.testpaperService.getTestpaperStatistics(id));
    }

    @GetMapping(value={"/{id}/ranking"})
    @SaCheckPermission(value={"testpaper:testpaper:query"})
    @Operation(summary="\u83b7\u53d6\u8bd5\u5377\u6392\u540d", description="\u83b7\u53d6\u8bd5\u5377\u6392\u540d\u6570\u636e")
    public R<?> ranking(@PathVariable Long id, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Testpaper] \u83b7\u53d6\u8bd5\u5377\u6392\u540d, id={}", (Object)id);
        return R.ok((Object)this.testpaperService.getUserRanking(id, "1", pageNo, pageSize));
    }

    @GetMapping(value={"/warehouse/list"})
    @SaCheckPermission(value={"testpaper:warehouse:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u9898\u5e93\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u9898\u5e93\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u7b5b\u9009")
    public R<?> warehouseList(@RequestParam(required=false) String keyword, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Testpaper] \u5206\u9875\u67e5\u8be2\u9898\u5e93\u5217\u8868, keyword={}", (Object)keyword);
        WarehouseQueryDTO query = new WarehouseQueryDTO(keyword == null ? "" : keyword, pageNo, pageSize);
        return R.ok(this.warehouseService.findWarehousePage(query));
    }

    @GetMapping(value={"/warehouse/{id}"})
    @SaCheckPermission(value={"testpaper:warehouse:query"})
    @Operation(summary="\u83b7\u53d6\u9898\u5e93\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u9898\u5e93\u8be6\u60c5\uff0c\u5305\u542b\u9898\u76ee\u4fe1\u606f")
    public R<?> warehouseDetail(@PathVariable Long id) {
        log.info("[Admin-Testpaper] \u83b7\u53d6\u9898\u5e93\u8be6\u60c5, id={}", (Object)id);
        return R.ok(this.warehouseService.getWarehouseDetail(id));
    }

    @PostMapping(value={"/warehouse"})
    @SaCheckPermission(value={"testpaper:warehouse:add"})
    @Operation(summary="\u521b\u5efa\u9898\u5e93", description="\u521b\u5efa\u65b0\u9898\u5e93\uff0c\u5305\u542b\u9898\u76ee\u914d\u7f6e")
    @Log(title="\u9898\u5e93\u7ba1\u7406", businessType=BusinessType.INSERT)
    public R<?> addWarehouse(@Validated @RequestBody WarehouseSaveDTO dto) {
        log.info("[Admin-Testpaper] \u521b\u5efa\u9898\u5e93, name={}", (Object)dto.getName());
        return R.ok((Object)this.warehouseService.saveWarehouse(dto, "1", "\u7ba1\u7406\u5458"));
    }

    @PutMapping(value={"/warehouse/{id}"})
    @SaCheckPermission(value={"testpaper:warehouse:edit"})
    @Operation(summary="\u4fee\u6539\u9898\u5e93", description="\u4fee\u6539\u9898\u5e93\u4fe1\u606f\u548c\u9898\u76ee\u914d\u7f6e")
    @Log(title="\u9898\u5e93\u7ba1\u7406", businessType=BusinessType.UPDATE)
    public R<?> updateWarehouse(@PathVariable Long id, @Validated @RequestBody WarehouseSaveDTO dto) {
        log.info("[Admin-Testpaper] \u4fee\u6539\u9898\u5e93, id={}", (Object)id);
        dto.setId(id);
        this.warehouseService.saveWarehouse(dto, "1", "\u7ba1\u7406\u5458");
        return R.ok();
    }

    @DeleteMapping(value={"/warehouse/{id}"})
    @SaCheckPermission(value={"testpaper:warehouse:remove"})
    @Operation(summary="\u5220\u9664\u9898\u5e93", description="\u5220\u9664\u9898\u5e93")
    @Log(title="\u9898\u5e93\u7ba1\u7406", businessType=BusinessType.DELETE)
    public R<?> deleteWarehouse(@PathVariable Long id) {
        log.info("[Admin-Testpaper] \u5220\u9664\u9898\u5e93, id={}", (Object)id);
        this.warehouseService.deleteWarehouse(id, "1");
        return R.ok();
    }

    @Generated
    public TestpaperAdminController(TestpaperService testpaperService, TestpaperWarehouseService warehouseService) {
        this.testpaperService = testpaperService;
        this.warehouseService = warehouseService;
    }
}
