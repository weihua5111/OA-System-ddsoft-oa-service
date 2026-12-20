package org.flowengine.common.monitor.slow.jvm;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * JVM GC 停顿留痕查询接口（/monitor/slow/jvm-pause）。
 *
 * <p>20261219-chenweihua：提供列表（limit 默认 50、上限 200，可选 beginTime/endTime）
 * 与汇总（总条数、最大停顿、平均停顿）。
 *
 * <p>与 {@code SlowLogController} 一致，只用 {@code @SaCheckLogin} 显式声明登录要求，
 * 不加 {@code @SaCheckPermission}：监控面是运维旁路数据，加权限码会让无权限种子环境直接 403；
 * 返回体不含业务敏感字段。
 */
@Slf4j
@SaCheckLogin
@RestController
@RequiredArgsConstructor
@RequestMapping("/monitor/slow/jvm-pause")
public class JvmPauseController {

    private final JvmPauseQueryService queryService;

    /** 列表：默认按发生时刻倒序 */
    @GetMapping
    public R<List<JvmPauseRecord>> list(
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        return R.ok(queryService.list(limit, beginTime, endTime));
    }

    /**
     * 汇总卡片：总条数、最大停顿、平均停顿。
     *
     * <p>20261219-chenweihua：补可选时间窗，与列表口径对齐——前端页面统一用同一个时间范围
     * 拉列表与汇总，汇总若忽略时间参数会出现「列表是当天、卡片是全量」的错位。
     */
    @GetMapping("/summary")
    public R<Map<String, Object>> summary(
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        return R.ok(queryService.summary(beginTime, endTime));
    }
}
