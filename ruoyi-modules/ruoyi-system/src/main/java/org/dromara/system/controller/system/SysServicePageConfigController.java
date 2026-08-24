package org.dromara.system.controller.system;

import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.R;
import org.dromara.common.idempotent.annotation.RepeatSubmit;
import org.dromara.common.log.annotation.Log;
import org.dromara.common.log.enums.BusinessType;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.page.TableDataInfo;
import org.dromara.common.web.core.BaseController;
import org.dromara.system.domain.bo.SysServicePageConfigBo;
import org.dromara.system.domain.vo.SysServicePageConfigVo;
import org.dromara.system.service.ISysServicePageConfigService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务页配置控制器。
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/servicePageConfig")
public class SysServicePageConfigController extends BaseController {

    private final ISysServicePageConfigService service;

    @GetMapping("/list")
    public TableDataInfo<SysServicePageConfigVo> list(SysServicePageConfigBo bo, PageQuery pageQuery) {
        return service.selectPageList(bo, pageQuery);
    }

    @GetMapping("/{id}")
    public R<SysServicePageConfigVo> getInfo(@PathVariable String id) {
        return R.ok(service.selectById(id));
    }

    @GetMapping("/pageKey/{pageKey}")
    public R<SysServicePageConfigVo> getByPageKey(@PathVariable String pageKey) {
        return R.ok(service.selectByPageKey(pageKey));
    }

    @Log(title = "服务页配置", businessType = BusinessType.INSERT)
    @RepeatSubmit
    @PostMapping("/save")
    public R<String> save(@Validated @RequestBody SysServicePageConfigBo bo) {
        return R.ok(service.saveConfig(bo));
    }

    @Log(title = "服务页配置", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        service.deleteById(id);
        return R.ok();
    }
}
