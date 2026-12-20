package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.domain.model.entity.AssetEvent;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.repository.AssetEventRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * M2 事件写入。为什么独立而不复用 M1 的 event 方法：单据生效/冲销必须把 billId/billNo
 * 落到事件流水，M1 的便捷方法固定写 null；这里补一个带单据引用的重载，不改 M1 行为。
 */
@Component
@RequiredArgsConstructor
public class M2EventWriter {

    private final AssetEventRepository eventRepository;

    public String write(AssetContext ctx, AssetInfo info, String eventType,
                        String fromValue, String toValue, Long billId, String billNo, String remark) {
        AssetEvent event = new AssetEvent();
        event.setAssetId(info.getId());
        event.setAssetNo(info.getAssetNo());
        event.setEventType(eventType);
        event.setFromValue(fromValue);
        event.setToValue(toValue);
        event.setBillId(billId);
        event.setBillNo(billNo);
        event.setEventTime(LocalDateTime.now());
        event.setDeptId(info.getDeptId());
        event.setLocationId(info.getLocationId());
        event.setOperator(ctx.userId());
        event.setOperatorName(String.valueOf(ctx.userId()));
        event.setRemark(remark);
        event.setTenantId(ctx.tenantId());
        event.setDelFlag("0");
        event.setCreateBy(ctx.userId());
        event.setCreateTime(LocalDateTime.now());
        eventRepository.save(event);
        return String.valueOf(event.getId());
    }

    /** 编号生成：时间戳 + 随机后缀，碰撞概率远低于业务并发量；唯一索引兜底 */
    public static String nextNo(String prefix) {
        String stamp = LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return prefix + stamp + suffix;
    }
}
