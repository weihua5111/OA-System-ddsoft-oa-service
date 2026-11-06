package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.cmd.ChangeLogCmd;
import org.flowengine.okr.application.service.ChangeLogApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.flowengine.okr.domain.enums.ChangeActionEnum;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 变更留痕接口（方案 §4 M7）。
 *
 * <p>20261010-chenweihua：<b>全只读</b>——留痕由业务服务在变更时自动写入，
 * 不存在「由前端提交一条变更记录」的场景。暴露写接口只会让留痕被伪造。
 *
 * <p>20261104-chenweihua：补充 POST 端点，仅用于「目标放弃、阻塞升级」等
 * 非新建操作的<b>手动补记</b>。正常业务变更仍由各 ApplicationService 自动 record()，
 * 前端不直接写这条链路。
 *
 * <p>20261106-chenweihua：权限点从 okr:cycle:query 拆出为 okr:changelog:list / :add。
 * 留痕是审计证据，写端点与读端点共用只读权限等于「能看的人就能伪造」。
 */
@Slf4j
@RestController("okrChangeLogController")
@RequestMapping("/okr/changelog")
@RequiredArgsConstructor
public class ChangeLogController {

    private final ChangeLogApplicationService changeLogService;

    /** 变更记录分页（周期级审计） */
    @SaCheckPermission("okr:changelog:list")
    @GetMapping("/page")
    public R<PageResultVO<FeOkrChangeLog>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                @RequestParam(required = false) Long cycleId,
                                                @RequestParam(required = false) String targetType,
                                                @RequestParam(required = false) Long targetId,
                                                @RequestParam(required = false) String action) {
        PageResult<FeOkrChangeLog> result =
                changeLogService.page(pageNum, pageSize, cycleId, targetType, targetId, action);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 某目标（O / KR / 周期）的变更历史 */
    @SaCheckPermission("okr:changelog:list")
    @GetMapping("/history")
    public R<List<FeOkrChangeLog>> history(@RequestParam String targetType,
                                           @RequestParam Long targetId) {
        return R.ok(changeLogService.history(targetType, targetId));
    }

    /** 某周期的全量变更 */
    @SaCheckPermission("okr:changelog:list")
    @GetMapping("/cycle/{cycleId}")
    public R<List<FeOkrChangeLog>> listByCycle(@PathVariable Long cycleId) {
        return R.ok(changeLogService.listByCycle(cycleId));
    }

    /**
     * 手动补记一条变更留痕（20261104-chenweihua）。
     * 用于目标放弃、阻塞升级等<b>不产生新行</b>、因而没有被自动留痕覆盖的操作；
     * 各 ApplicationService 的自动留痕不走这里。
     *
     * <p>20261106-chenweihua：两处收口——
     * ①操作人只认登录态，不接受请求体里的 operatorId／operatorName。
     * 留痕要回答的第一个问题就是「谁改的」，让客户端自报等于允许把责任记在别人头上
     * （与 InterventionController 同口径，取不到登录人不静默回退）。
     * ②动作必须是封闭枚举里的值，拼错当场报错而不是兜底成「修改」。
     */
    @SaCheckPermission("okr:changelog:add")
    @PostMapping
    public R<FeOkrChangeLog> create(@RequestBody ChangeLogCmd cmd) {
        ChangeActionEnum action = ChangeActionEnum.ofCode(cmd.getAction());
        if (action == null) {
            // 在 API 边界拦非法枚举值：错误信息直接列出合法取值，而不是等到 service 里报「动作不能为空」
            String legal = Arrays.stream(ChangeActionEnum.values())
                    .map(ChangeActionEnum::getCode)
                    .collect(Collectors.joining(" / "));
            throw new ServiceException("非法变更动作：" + cmd.getAction() + "（可选 " + legal + "）");
        }
        FeOkrChangeLog entry = changeLogService.record(
                cmd.getTargetType(),
                cmd.getTargetId(),
                cmd.getCycleId(),
                action,
                cmd.getFieldName(),
                cmd.getBeforeValue(),
                cmd.getAfterValue(),
                cmd.getReason(),
                LoginHelper.getUserId(),
                LoginHelper.getUsername());
        return R.ok(entry);
    }
}
