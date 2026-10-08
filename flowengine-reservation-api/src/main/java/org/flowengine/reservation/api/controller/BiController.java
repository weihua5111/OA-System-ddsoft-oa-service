package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.api.vo.BiPanelVO;
import org.flowengine.reservation.application.service.BiQueryApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * BI 大屏接口。
 * 20261007-chenweihua：P0 §1.4 冻结——GET /reservation/bi/panel?panel=code，
 * 权限 reservation:bi:view（大屏是管理视角数据，不放匿名）。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/bi")
@RequiredArgsConstructor
public class BiController {

    private final BiQueryApplicationService biQueryService;

    /**
     * 面板数据（前端大屏按 refreshSeconds 轮询）。
     * 审计修复：前端传 panelId、冻结字面用 panel——两个参数名都收，
     * 兼容已有前端，不再为参数名扯皮（面板编码优先）。
     */
    @SaCheckPermission("reservation:bi:view")
    @GetMapping("/panel")
    public R<BiPanelVO> panel(@RequestParam(required = false) String panel,
                              @RequestParam(required = false) String panelId) {
        String code = panel == null || panel.isBlank() ? panelId : panel;
        return R.ok(biQueryService.panel(code));
    }
}
