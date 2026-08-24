package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.AddressSettingService;
import org.flowengine.admin.domain.model.business.entity.AddressSetting;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 通讯录整体配置控制器（默认级别 + 三类人员范围）
 * 路径：/system/addressSetting
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feAddressSettingController")
@RequestMapping("/system/addressSetting")
@RequiredArgsConstructor
public class AddressSettingController {

    private final AddressSettingService service;

    /** 获取全部 4 个 key 配置 */
    @SaCheckPermission("system:address:list")
    @GetMapping("/list")
    public R<List<AddressSetting>> list() {
        return R.ok(service.listAll());
    }

    /** 全量保存 4 个 key（前端一次性提交） */
    @SaCheckPermission("system:address:edit")
    @PostMapping("/saveAll")
    public R<Void> saveAll(@RequestBody List<AddressSetting> data) {
        log.info("保存通讯录整体配置，共 {} 项", data == null ? 0 : data.size());
        return service.saveAll(data) ? R.ok() : R.fail();
    }

    /** 单 key 保存（兼容老调用） */
    @SaCheckPermission("system:address:edit")
    @PostMapping
    public R<Void> save(@Validated @RequestBody AddressSetting entity) {
        return service.save(entity) ? R.ok() : R.fail();
    }
}