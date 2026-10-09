package org.flowengine.reservation.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.application.service.SlotInventoryApplicationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
    /**
     * 生成时段库存（手工触发）。
     * 正常情况下由定时任务每日滚动生成，此接口用于「配置改完立刻生效」与运维补数据。
     *
     * <p><b>兼容两种入参</b>：前端 slot 生成表单只提交 {@code {slotRuleId, from, to}}（body），
     * 旧运维入口用 {@code serviceId + dateFrom/dateTo}（query param）。
     * body 优先：带 slotRuleId 时按其所属服务展开；只带 serviceId 时直接按服务展开；
     * 都没有再退回 query param 的 serviceId。这样不破坏历史调用方，又能对齐 §1.4 冻结契约。
     *
     * @param body      前端体：slotRuleId / serviceId / from / to
     * @param serviceId 服务主键（query param 兜底）
     * @param dateFrom  起始日期（含），不传则从今天起
     * @param dateTo    截止日期（含），不传则按服务规则的提前生成天数推算
     * @return 新生成的时段数
     */
    @SaCheckPermission("reservation:config:slot:generate")
    @PostMapping("/generate")
    public R<Integer> generate(@RequestBody(required = false) GenerateBody body,
                               @RequestParam(required = false) String serviceId,
                               @RequestParam(required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
                               @RequestParam(required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        if (body != null && body.slotRuleId != null) {
            return R.ok(slotInventoryService.generateByRule(body.slotRuleId,
                    parseDate(body.from, dateFrom), parseDate(body.to, dateTo)));
        }
        if (body != null && body.serviceId != null) {
            return R.ok(slotInventoryService.generate(body.serviceId,
                    parseDate(body.from, dateFrom), parseDate(body.to, dateTo)));
        }
        if (serviceId != null) {
            return R.ok(slotInventoryService.generate(parseId(serviceId), dateFrom, dateTo));
        }
        throw new ServiceException("slotRuleId 或 serviceId 至少传一个");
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
            throw new ServiceException("ID 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("ID 格式错误：" + raw);
        }
    }

    /**
     * 解析日期：body 里的 from/to 可能是 ISO 日期（yyyy-MM-dd）或 epoch 毫秒/秒，
     * 优先用 body 值，为空时退回 query param 的 LocalDate。
     */
    private static LocalDate parseDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String trimmed = raw.trim();
        if (trimmed.matches("\\d{13}")) {
            return Instant.ofEpochMilli(Long.parseLong(trimmed)).atZone(ZoneId.systemDefault()).toLocalDate();
        }
        if (trimmed.matches("\\d{10}")) {
            return Instant.ofEpochSecond(Long.parseLong(trimmed)).atZone(ZoneId.systemDefault()).toLocalDate();
        }
        return LocalDate.parse(trimmed);
    }

    /** /generate 请求体：规则或服务的其一 + 日期区间 */
    private static class GenerateBody {
        public Long serviceId;
        public Long slotRuleId;
        public String from;
        public String to;
    }
}