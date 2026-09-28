package org.flowengine.workflow.application.workflow.service.stepsetting;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.ZoneOffset;
import java.util.HexFormat;

/**
 * 步骤配置 etag 计算 —— PR #2 独立工具。
 *
 * <p>算法：{@code "v" + SHA-256(updateTime_millis + "|" + stepId + "|" + updateBy) 前 8 字节（16 hex 字符）}。
 *
 * <p>设计要点：
 * <ul>
 *   <li>时间戳保证"任一字段变更"etag 必然变化（DB 触发器更新 update_time）</li>
 *   <li>stepId 避免跨 step 冲突</li>
 *   <li>updateBy 让"被他人改了"也能触发不匹配</li>
 *   <li>前 16 hex = 64 bit 熵，足够避免误判</li>
 * </ul>
 *
 * <p>首字节 {@code v} 是协议标识（RFC 7232 弱 etag 不强制；本项目用强 etag 但保留版本前缀便于将来切换）。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Component
public class StepSettingEtagCalculator {

    /**
     * 从 PO 计算 etag。
     * <p>注意：传入的 PO 必须是"已持久化状态"，不能用入参直接计算（因为时间戳还没更新）。
     */
    public String compute(StepSetting po) {
        if (po == null || po.getStepId() == null) {
            throw new IllegalArgumentException("computeEtag: po / stepId 不能为空");
        }
        String ts = po.getUpdateTime() == null ? "null"
                : po.getUpdateTime().toInstant(ZoneOffset.UTC).toEpochMilli() + "";
        String author = po.getUpdateBy() == null ? "null" : po.getUpdateBy();
        String input = ts + "|" + po.getStepId() + "|" + author;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            // 2026-09-26 安全扫描对标处理：原手工 String.format("%02x") 循环被 bad-hexa 规则命中，
            // 改用 JDK HexFormat；仅取前 8 字节保持 ETag 长度（16 hex）与协议语义完全不变。
            String hex = HexFormat.of().formatHex(hash, 0, 8);
            return "\"" + hex + "\"";
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 是 JDK 必选算法，理论上不会发生
            log.error("[StepSettingEtag] SHA-256 不可用，回退 hashCode", e);
            return "\"" + Integer.toHexString(input.hashCode()) + "\"";
        }
    }
}