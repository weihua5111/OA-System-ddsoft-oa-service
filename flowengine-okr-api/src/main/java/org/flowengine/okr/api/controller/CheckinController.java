package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.service.CheckinApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrCheckin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 打卡接口（方案 §4 M4）。
 * 20261010-chenweihua：打卡是 KR 进度的唯一写入口，故除读接口外全部需要 edit 权限。
 */
@Slf4j
@RestController("okrCheckinController")
@RequestMapping("/okr/checkin")
@RequiredArgsConstructor
public class CheckinController {

    private final CheckinApplicationService checkinService;

    /** 打卡分页列表 */
    @SaCheckPermission("okr:checkin:list")
    @GetMapping("/page")
    public R<PageResultVO<FeOkrCheckin>> page(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              @RequestParam(required = false) Long cycleId,
                                              @RequestParam(required = false) Long keyResultId,
                                              @RequestParam(required = false) Long ownerId) {
        PageResult<FeOkrCheckin> result = checkinService.page(pageNum, pageSize, cycleId, keyResultId, ownerId);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /**
     * 某 KR 的打卡历史（打卡日历）。
     *
     * <p>20261110-chenweihua（日打卡）：granularity 可选，week/day 只回该粒度，
     * 不传回全部——老页面不传参也必须看到和以前一样的结果，故不给默认值。
     *
     * @param keyResultId KR 主键
     * @param granularity 打卡粒度：week 周打卡 / day 日打卡 / 空 全部
     */
    @SaCheckPermission("okr:checkin:list")
    @GetMapping("/history/{keyResultId}")
    public R<List<FeOkrCheckin>> history(@PathVariable Long keyResultId,
                                         @RequestParam(required = false) String granularity) {
        return R.ok(checkinService.history(keyResultId, granularity));
    }

    /**
     * 打卡日历（按周铺格，未打卡周次也占位）。
     * 20261010-chenweihua：与 /history 的区别——history 只回有记录的周次（明细），
     * calendar 铺满整个周期（视图）。前端画日历要的是后者，用 history 自己补空格
     * 会在「周期中途改变总周数」时补错。
     *
     * @param weekFrom 起始周次（可空，默认第 1 周）
     * @param weekTo   结束周次（可空，默认周期末）
     */
    @SaCheckPermission("okr:checkin:list")
    @GetMapping("/calendar/{keyResultId}")
    public R<List<CheckinApplicationService.CalendarCell>> calendar(
            @PathVariable Long keyResultId,
            @RequestParam(required = false) Integer weekFrom,
            @RequestParam(required = false) Integer weekTo) {
        return R.ok(checkinService.calendar(keyResultId, weekFrom, weekTo));
    }

    /** 最新信心度（看板信号，无记录时返回空值而非报错） */
    @SaCheckPermission("okr:checkin:list")
    @GetMapping("/confidence/{keyResultId}")
    public R<String> latestConfidence(@PathVariable Long keyResultId) {
        return R.ok(checkinService.latestConfidence(keyResultId).orElse(null));
    }

    /**
     * 提交打卡（同时回写 KR 的当前值/进度/建议分）。
     * 20261110-chenweihua：入参多一个 granularity（week 周卡 / day 日卡），
     * 不传按周卡处理，老前端不用改也能继续用；路径与权限码刻意不动。
     */
    @SaCheckPermission("okr:checkin:add")
    @PostMapping
    public R<Long> submit(@RequestBody FeOkrCheckin checkin) {
        return R.ok(checkinService.submit(checkin));
    }

    /** 修正打卡指标值 */
    @SaCheckPermission("okr:checkin:edit")
    @PostMapping("/{id}/value")
    public R<Void> updateValue(@PathVariable Long id, @RequestParam BigDecimal currentValue) {
        checkinService.updateCurrentValue(id, currentValue);
        return R.ok();
    }

    /** 更新打卡的文字描述与信心度（不改指标值） */
    @SaCheckPermission("okr:checkin:edit")
    @PostMapping("/{id}/narrative")
    public R<Void> updateNarrative(@PathVariable Long id,
                                   @RequestParam(required = false) String confidence,
                                   @RequestParam(required = false) String progressDesc) {
        checkinService.updateNarrative(id, confidence, progressDesc);
        return R.ok();
    }

    /** 删除打卡 */
    @SaCheckPermission("okr:checkin:remove")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        checkinService.remove(id);
        return R.ok();
    }
}
