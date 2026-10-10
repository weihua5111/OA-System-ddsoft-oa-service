package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.service.ChangeLogApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrChangeLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 变更留痕接口（方案 §4 M7）。
 * 20261010-chenweihua：<b>全只读</b>——留痕由业务服务在变更时自动写入，
 * 不存在「由前端提交一条变更记录」的场景。暴露写接口只会让留痕被伪造。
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
}
