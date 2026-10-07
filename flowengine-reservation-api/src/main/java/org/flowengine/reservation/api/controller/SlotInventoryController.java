package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.reservation.application.service.SlotInventoryApplicationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 时段库存接口（生成 / 查询）。
 * 20261007-chenweihua：路径挂 /reservation/slot/**，权限码 reservation:config:slot:*。
 *
 * <p>刻意<b>不</b>暴露 reserve/release 端点：占用与释放只能由下单/取消流程通过
 * 领域端口触发。一旦开放 HTTP 入口，任何人都能绕过订单直接改库存，
 * 超卖防线也就名存实亡了。
 */
@Slf4j
@RestController
@RequestMapping("/reservation/slot")
@RequiredArgsConstructor
public class SlotInventoryController {

    private final SlotInventoryApplicationService slotInventoryService;

    /** 单次查询允许返回的最大天数：时段量随天数线性增长，不设限会被前端一次拉爆 */
    private static final int MAX_QUERY_DAYS = 31;

    /**
     * 生成时段库存（手工触发）。
     * 正常情况下由定时任务每日滚动生成，此接口用于「配置改完立刻生效」与运维补数据。
     *
     * @param serviceId 服务主键
     * @param dateFrom  起始日期（含），不传则从今天起
     * @param dateTo    截止日期（含），不传则按服务规则的提前生成天数推算
     * @return 新生成的时段数
     */
    @SaCheckPermission("reservation:config:slot:generate")
    @PostMapping("/generate")
    public R<Integer> generate(@RequestParam String serviceId,
                               @RequestParam(required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                               @RequestParam(required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return R.ok(slotInventoryService.generate(parseId(serviceId), dateFrom, dateTo));
    }

    /**
     * 查时段库存（前台时段选择器）。
     *
     * @param serviceId  服务主键
     * @param resourceId 资源主键，可空（查服务级公共库存）
     * @param dateFrom   起始日期（含），默认今天
     * @param dateTo     截止日期（含），默认起始日期当天
     * @return 时段列表，含 capacity/bookedCount/lockedCount/remain
     */
    @SaCheckPermission("reservation:config:slot:list")
    @GetMapping("/query")
    public R<List<SlotInventoryApplicationService.SlotView>> query(
            @RequestParam String serviceId,
            @RequestParam(required = false) Long resourceId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        LocalDate start = dateFrom != null ? dateFrom : LocalDate.now();
        LocalDate end = dateTo != null ? dateTo : start;
        if (end.isBefore(start)) {
            return R.ok(List.of());
        }
        // 夹住查询跨度：一次拉一年等于把整年的库存行全查出来，
        // 前端也用不上，超时反而让「查最近一周」这个正常请求跟着变慢
        if (ChronoUnit.DAYS.between(start, end) >= MAX_QUERY_DAYS) {
            end = start.plusDays(MAX_QUERY_DAYS - 1);
        }
        return R.ok(slotInventoryService.querySlots(parseId(serviceId), resourceId, start, end));
    }

    private static Long parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("ID 格式错误：" + raw);
        }
    }
}