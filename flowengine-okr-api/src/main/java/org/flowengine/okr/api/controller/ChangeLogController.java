package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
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

import java.util.List;

/**
 * 变更留痕接口（方案 §4 M7）。
 *
 * <p>20261010-chenweihua：<b>全只读</b>——留痕由业务服务在变更时自动写入，
 * 不存在「由前端提交一条变更记录」的场景。暴露写接口只会让留痕被伪造。
 *
 * <p>20261104-chenweihua：补充 POST 端点，仅用于「目标放弃、阻塞升级」等
 * 非新建操作的<b>手动补记</b>。正常业务变更仍由各 ApplicationService 自动 record()，
 * 前端不直接写这条链路。
 */
@Slf4j
@RestController("okrChangeLogController")
@RequestMapping("/okr/changelog")
@RequiredArgsConstructor
public class ChangeLogController {

    private final ChangeLogApplicationService changeLogService;

    /** 变更记录分页（周期级审计） */
    @SaCheckPermission("okr:cycle:query")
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
    @SaCheckPermission("okr:cycle:query")
    @GetMapping("/history")
    public R<List<FeOkrChangeLog>> history(@RequestParam String targetType,
                                           @RequestParam Long targetId) {
        return R.ok(changeLogService.history(targetType, targetId));
    }

    /** 某周期的全量变更 */
    @SaCheckPermission("okr:cycle:query")
    @GetMapping("/cycle/{cycleId}")
    public R<List<FeOkrChangeLog>> listByCycle(@PathVariable Long cycleId) {
        return R.ok(changeLogService.listByCycle(cycleId));
    }

    /**
     * 手动补记一条变更留痕（20261104-chenweihua）。
     * 仅用于目标放弃、阻塞升级等非新建操作；正常业务变更由服务自动写入。
     */
    @SaCheckPermission("okr:cycle:query")
    @PostMapping
    public R<FeOkrChangeLog> create(@RequestBody ChangeLogCmd cmd) {
        FeOkrChangeLog entry = changeLogService.record(
                cmd.getTargetType(),
                cmd.getTargetId(),
                cmd.getCycleId(),
                ChangeActionEnum.ofCode(cmd.getAction()),
                cmd.getFieldName(),
                cmd.getBeforeValue(),
                cmd.getAfterValue(),
                cmd.getReason(),
                cmd.getOperatorId(),
                cmd.getOperatorName());
        return R.ok(entry);
    }
}
