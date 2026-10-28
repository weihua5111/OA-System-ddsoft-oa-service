package org.flowengine.web.runner;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.sse.utils.SseMessageUtils;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeEngineService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 20261025-chenweihua-新增：OnlyOffice 引擎状态监控。
 *
 * <p><b>它解决三个问题</b>：</p>
 * <ol>
 *   <li><b>启动时给出明确结论</b>：服务刚起来时，DS 到底能不能用？
 *       以前要等用户点开一个文件、看到编辑器转圈半天，才知道 DS 没起来。
 *       现在启动完成的那一刻就探一次活，把结论直接打在启动日志里。</li>
 *   <li><b>DS 事后被修好时能自动发现</b>：靠「用户打开文件时顺便探活」，
 *       恢复是要等用户操作的；后台按节奏自己探，状态一变就知道。</li>
 *   <li><b>把状态变化通知到前端</b>：DS 修好后，正在用 OA 的人不必等缓存过期才知道，
 *       下次打开文件就能直接用上。</li>
 * </ol>
 *
 * <p><b>为什么放 server 模块</b>：这个类要用 {@link SseMessageUtils} 广播状态，
 * 而 filemanager 模块没有依赖 common-sse；server 模块同时依赖了 filemanager-api 与
 * common-sse，是唯一能同时拿到两者的位置。</p>
 *
 * <p><b>为什么只在「状态变化」时才发通知</b>：探活每 10 秒一次，
 * 每次都推一条消息等于把前端和网络刷爆。状态不变时安静即可 ——
 * 反正前端下次打开文件时也会问一次。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@Order(Ordered.LOWEST_PRECEDENCE - 50)
public class OnlyOfficeEngineMonitor implements ApplicationRunner {

    private final OnlyOfficeEngineService engineService;
    private final ObjectMapper objectMapper;

    /** SSE 消息类型：前端据此识别「这是引擎状态，不是站内信」，从而不会弹通知框。 */
    private static final String SSE_TYPE = "onlyoffice-status";

    /**
     * 20261026-chenweihua：连续多少轮不可用才升级成 ERROR 级告警。
     *
     * <p><b>为什么要分级</b>：DS 的健康检查是一次真实网络往返，
     * 文档正在转换时会慢到秒级，偶尔一次失败不代表 DS 挂了。
     * 第 1 轮只记 WARN（状态翻转，够定位了），
     * 连续 3 轮（约 30 秒）仍然不可用才判定为「真故障」并记 ERROR ——
     * 这样运维在日志里一眼能分出「抖了一下」和「DS 真的挂了」。</p>
     */
    private static final int UNAVAILABLE_ERROR_ROUNDS = 3;

    /**
     * 20261026-chenweihua：连续不可用的轮次。
     *
     * <p>与 {@code lastBroadcastAvailable} 的区别：后者记的是「对外广播的状态」，
     * 只在状态翻转时变；这个记的是「连续失败了几轮」，即使对外状态没变也会累加。</p>
     */
    private volatile int unavailableRounds;

    /** 20261026-chenweihua：引擎开始不可用的时刻（毫秒），0 表示当前可用。 */
    private volatile long unavailableSinceAt;

    /**
     * 20261025-chenweihua：上一次已广播的状态。
     *
     * <p>用 {@code Boolean} 而不是 {@code boolean}：null 表示「还没广播过」，
     * 与「广播过 false（不可用）」区分开 —— 否则启动时若 DS 不可用，
     * 会被误判成「状态没变化」而不通知前端。</p>
     */
    private volatile Boolean lastBroadcastAvailable;

    @Override
    public void run(ApplicationArguments args) {
        // 20261025-chenweihua-新增：先做端点配置自检，再报引擎状态。
        // 【为什么放在最前面】地址配歪时 DS 依然是「健康」的，available 会是 true，
        // 报「引擎已就绪」会让人以为一切正常；而真正的故障（保存时抛
        // 「回调下载地址与已配置的 Document Server 主机不一致」）要到用户保存那一刻才出现。
        // 配置是启动时读定的，这一刻就能判出对错，就别拖到生产环境丢文档。
        reportEndpointConsistency();

        boolean available = engineService.probeNow();
        lastBroadcastAvailable = available;
        if (available) {
            log.info("【OnlyOffice】引擎已就绪，文档预览/编辑将走 OnlyOffice。地址={}",
                    engineService.getEngineStatus(false).get("apiUrl"));
        } else {
            log.warn("【OnlyOffice】引擎当前不可用，文档预览/编辑将回落到原有方案。地址={} 原因={}",
                    engineService.getEngineStatus(false).get("apiUrl"),
                    engineService.getEngineStatus(false).get("message"));
            log.warn("【OnlyOffice】请确认 Document Server 容器是否在运行：docker ps --filter name=onlyoffice");
        }
    }

    /**
     * 20261025-chenweihua-新增：把端点配置自检结论打进启动日志。
     *
     * <p>用 log.error 而不是 log.warn：这类问题一旦存在，文档就存不进去，
     * 属于「必须改」而不是「可以留意」。</p>
     */
    private void reportEndpointConsistency() {
        java.util.List<String> issues = engineService.getEndpointIssues();
        if (issues.isEmpty()) {
            log.info("【OnlyOffice】端点配置自检通过：api-url / callback-url / file-download-url 主机一致");
            return;
        }
        for (String issue : issues) {
            log.error("【OnlyOffice】端点配置自检不通过：{}", issue);
        }
        log.error("【OnlyOffice】以上问题会导致「文档能打开但保存不进去」，"
                + "请先修正上述地址再让用户使用文档编辑功能");
    }

    /**
     * 20261025-chenweihua：后台定期探活，状态一变就记日志并通知前端。
     *
     * <p>{@code fixedDelayString} 从配置读，间隔可调；默认 10 秒。</p>
     */
    @Scheduled(
            fixedDelayString = "${flowengine.onlyoffice.monitor-interval-seconds:10}000",
            initialDelayString = "${flowengine.onlyoffice.monitor-interval-seconds:10}000")
    public void monitor() {
        boolean available = engineService.probeNow();
        Boolean previous = lastBroadcastAvailable;

        // 20261026-chenweihua：分级告警 —— 状态没变也要累计「连续不可用轮次」。
        // 【为什么不打扰用户】DS 挂掉时前端会静默回落到原有预览链（底部有个小标签说明原因），
        //   不弹窗、不打断操作；告警只落在服务端日志里，运维看日志即可定位。
        if (available) {
            if (unavailableRounds > 0) {
                long downMs = unavailableSinceAt > 0 ? System.currentTimeMillis() - unavailableSinceAt : 0L;
                log.info("【OnlyOffice】引擎已恢复可用（此前不可用约 {} 秒），文档预览/编辑已切回 OnlyOffice。",
                        downMs / 1000);
            }
            unavailableRounds = 0;
            unavailableSinceAt = 0L;
        } else {
            unavailableRounds++;
            if (unavailableRounds == 1) {
                unavailableSinceAt = System.currentTimeMillis();
            } else if (unavailableRounds == UNAVAILABLE_ERROR_ROUNDS) {
                // 连续多轮不可用 ⇒ 判定为 Document Server 真故障，记 ERROR 并给出排查动作
                log.error("【OnlyOffice】引擎连续 {} 轮探活失败，判定为 Document Server 真故障；"
                                + "文档预览/编辑会静默回落到原有方案（用户不会收到弹窗，排查看这条日志即可）。",
                        UNAVAILABLE_ERROR_ROUNDS);
                log.error("【OnlyOffice】原因={} 地址={}",
                        engineService.getEngineStatus(false).get("message"),
                        engineService.getEngineStatus(false).get("apiUrl"));
                log.error("【OnlyOffice】排查三连："
                        + "① docker ps --filter name=onlyoffice-document-server 看容器是否 unhealthy；"
                        + "② docker exec onlyoffice-document-server supervisorctl status 看 docservice 是否 RUNNING；"
                        + "③ curl -s http://<DS 地址>/healthcheck 期望输出 true。"
                        + "（容器 unhealthy 但进程还在时，多半是 supervisord 静默死亡，需要重启容器）");
            }
        }

        if (previous != null && previous == available) {
            // 状态没变 —— 不广播，避免每 10 秒刷一次
            return;
        }
        lastBroadcastAvailable = available;
        if (available) {
            log.info("【OnlyOffice】引擎变为可用，文档预览/编辑将切回 OnlyOffice。");
        } else {
            log.warn("【OnlyOffice】引擎变为不可用，文档预览/编辑将回落到原有方案。原因={}",
                    engineService.getEngineStatus(false).get("message"));
        }
        publish(available);
    }

    /**
     * 20261025-chenweihua：把状态变化广播给前端。
     *
     * <p>走 {@link SseMessageUtils#publishAll(String)}：它是群发（不指定用户），
     * 而且经 Redis pub/sub 转发，多实例部署时每个实例上的连接都能收到。</p>
     */
    private void publish(boolean available) {
        if (!SseMessageUtils.isEnable()) {
            return;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("available", available);
            payload.put("message", engineService.getEngineStatus(false).get("message"));

            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("type", SSE_TYPE);
            envelope.put("message", payload);

            SseMessageUtils.publishAll(objectMapper.writeValueAsString(envelope));
        } catch (Exception e) {
            // 通知失败不影响主流程：前端下次打开文件时仍会问一次状态
            log.warn("【OnlyOffice】引擎状态通知发送失败: {}", e.getMessage());
        }
    }
}
