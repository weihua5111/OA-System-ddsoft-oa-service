package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.application.service.OkrChainApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 链路视图接口（方案 §四 M12，本期实做非占位）。
 *
 * <p>20261010-chenweihua：<b>本控制器刻意只有 GET</b>。
 * 方案 §二「唯一自动化：任务/项目进度在 KR 详情页纯展示（不落库）」
 * 意味着这个视图在 API 层面就不该有任何写入口——没有 PUT/POST，
 * 也就不存在「顺手把任务进度同步给 KR」的实现位置。
 *
 * <p>权限复用 okr:goal:list（与 ObjectiveController / ProjectGatewayController 同一命名空间；
 * 仓库里没有 okr:objective:* 权限点）。
 */
@Slf4j
@RestController("okrChainController")
@RequestMapping("/okr/chain")
@RequiredArgsConstructor
public class ChainController {

    private final OkrChainApplicationService chainService;

    /**
     * 单个 KR 的链路：KR → 任务 → 项目。
     * 20261010-chenweihua：三层各自独立返回，前端不得自行合并成「整体完成度」。
     */
    @SaCheckPermission("okr:goal:list")
    @GetMapping("/keyResult/{keyResultId}")
    public R<OkrChainApplicationService.OkrChainView> chainOfKeyResult(
            @PathVariable Long keyResultId) {
        return R.ok(chainService.chainOfKeyResult(keyResultId));
    }

    /** 某目标下全部 KR 的链路（目标详情页一次取回，避免 N+1 请求） */
    @SaCheckPermission("okr:goal:list")
    @GetMapping("/objective/{objectiveId}")
    public R<List<OkrChainApplicationService.OkrChainView>> chainOfObjective(
            @PathVariable Long objectiveId) {
        return R.ok(chainService.chainOfObjective(objectiveId));
    }
}
