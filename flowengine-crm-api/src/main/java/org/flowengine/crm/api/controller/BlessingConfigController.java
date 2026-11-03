package org.flowengine.crm.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.crm.api.vo.CrmBlessingConfigVO;
import org.flowengine.crm.application.cmd.BlessingConfigCmd;
import org.flowengine.crm.application.service.BlessingConfigApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 自动祝福功能设置接口（BP-07）。
 *
 * <p>20261102-chenweihua：Controller 只做参数接收 → 转发 → 组装返回，不写业务规则（规范 R5）。
 *
 * <p><b>按档位取 / 按档位存</b>：生日档与节假日档是两张页面，但共用一张表，
 * 所以路径上带 configKind（birthday / holiday），不传就不知道是哪一页。
 */
@Slf4j
@RestController("crmBlessingConfigController")
@RequestMapping("/crm/blessing-config")
@RequiredArgsConstructor
public class BlessingConfigController {

    private final BlessingConfigApplicationService configService;

    /**
     * 取某一档的自动祝福配置。
     *
     * <p>20261102-chenweihua：还没保存过时返回一份默认配置而不是 404 ——
     * 页面打开就要有初值，「没保存过」是正常状态。
     */
    @SaCheckPermission("crm:blessing-config:query")
    @GetMapping("/{configKind}")
    public R<CrmBlessingConfigVO> get(@PathVariable String configKind) {
        return R.ok(configService.get(configKind));
    }

    /**
     * 保存某一档的自动祝福配置（按档位 upsert）。
     *
     * <p>20261102-chenweihua：页面上只有「保存」一个动作，没有「新增」，
     * 所以传不传 id 都落到同一条记录上。
     */
    @SaCheckPermission("crm:blessing-config:edit")
    @PostMapping
    public R<String> save(@RequestBody BlessingConfigCmd cmd) {
        return R.ok("操作成功", String.valueOf(configService.save(cmd)));
    }
}
