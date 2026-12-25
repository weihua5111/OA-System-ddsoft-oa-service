package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.system.domain.SysD9MobileWorkbench;
import org.flowengine.system.domain.SysD9ReplayGuard;
import org.flowengine.system.mapper.SysD9MobileWorkbenchMapper;
import org.flowengine.system.mapper.SysD9ReplayGuardMapper;
import org.flowengine.system.service.D9MobileActionPort;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 多端工作台同源投影与企微免登治理：权限在服务端强制校验，写入幂等并留痕。 */
@Service
@RequiredArgsConstructor
public class D9MobileActionService implements D9MobileActionPort {

    private static final Set<String> CHANNELS = Set.of("MOBILE", "WECOM");
    private static final List<String> COUNT_TYPES = List.of("MESSAGE", "TODO", "APPROVAL", "TASK", "CALENDAR");
    private static final String REPLAY_CHANNEL = "WECOM_TICKET";

    private final SysD9MobileWorkbenchMapper mapper;
    private final SysD9ReplayGuardMapper replayGuardMapper;
    private final D9ActionSupport support;

    @Override
    public Map<String, Object> workbench(String channel, String deviceId, String entryType, String syncCursor) {
        String tenantId = support.requirePermission("system:mobile:query");
        if (channel == null || !CHANNELS.contains(channel)) {
            throw new ServiceException("[D9_MOBILE_CHANNEL_INVALID] 渠道仅支持 MOBILE 或 WECOM");
        }
        String dev = support.requireNonBlank(deviceId, "deviceId");
        String type = entryType == null || entryType.isBlank() ? null : entryType.trim();
        String cursor = syncCursor == null || syncCursor.isBlank() ? null : syncCursor.trim();

        LambdaQueryWrapper<SysD9MobileWorkbench> wrapper = new LambdaQueryWrapper<SysD9MobileWorkbench>()
                .eq(SysD9MobileWorkbench::getTenantId, tenantId)
                .eq(SysD9MobileWorkbench::getChannel, channel)
                .eq(SysD9MobileWorkbench::getDeviceId, dev)
                .eq(type != null, SysD9MobileWorkbench::getEntryType, type)
                .gt(cursor != null, SysD9MobileWorkbench::getSyncCursor, cursor)
                .orderByAsc(SysD9MobileWorkbench::getEntryType, SysD9MobileWorkbench::getAggregateId,
                        SysD9MobileWorkbench::getSyncCursor, SysD9MobileWorkbench::getId);
        List<SysD9MobileWorkbench> rows = new ArrayList<>(mapper.selectList(wrapper));
        rows.sort(Comparator.comparing(SysD9MobileWorkbench::getEntryType, Comparator.nullsLast(String::compareTo))
                .thenComparing(SysD9MobileWorkbench::getAggregateId, Comparator.nullsLast(String::compareTo))
                .thenComparing(SysD9MobileWorkbench::getSyncCursor, Comparator.nullsLast(String::compareTo))
                .thenComparing(SysD9MobileWorkbench::getId, Comparator.nullsLast(Long::compareTo)));

        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String countType : COUNT_TYPES) {
            counts.put(countType, 0);
        }
        String nextCursor = cursor == null ? "" : cursor;
        List<Map<String, Object>> entries = new ArrayList<>();
        for (SysD9MobileWorkbench row : rows) {
            String rowType = row.getEntryType();
            if (rowType != null && counts.containsKey(rowType)) {
                counts.put(rowType, counts.get(rowType) + 1);
            }
            String rowCursor = row.getSyncCursor();
            if (rowCursor != null && rowCursor.compareTo(nextCursor) > 0) {
                nextCursor = rowCursor;
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("entryType", rowType);
            entry.put("aggregateId", row.getAggregateId());
            entry.put("title", row.getTitle());
            entry.put("status", row.getStatus());
            entry.put("syncCursor", rowCursor);
            entries.add(entry);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tenantId", tenantId);
        out.put("channel", channel);
        out.put("deviceId", dev);
        out.put("entries", entries);
        out.put("counts", counts);
        out.put("syncCursor", nextCursor);
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> verifyWecomTicket(String ticket, String timestamp, String nonce,
                                                 String signature, String secret) {
        String tenantId = support.requirePermission("system:mobile:query");
        String cleanTicket = support.requireNonBlank(ticket, "ticket");
        String cleanNonce = support.requireNonBlank(nonce, "nonce");
        String timestampText = timestamp == null ? null : String.valueOf(timestamp).trim();
        support.verifyTimestamp(timestampText, 300);
        String payload = support.canonical(tenantId, cleanTicket, timestampText, cleanNonce);
        support.verifyHmac(secret, payload, signature);

        SysD9ReplayGuard existed = replayGuardMapper.selectOne(new LambdaQueryWrapper<SysD9ReplayGuard>()
                .eq(SysD9ReplayGuard::getTenantId, tenantId)
                .eq(SysD9ReplayGuard::getChannel, REPLAY_CHANNEL)
                .eq(SysD9ReplayGuard::getNonce, cleanNonce)
                .last("LIMIT 1"));
        if (existed != null) {
            throw new ServiceException("[D9_REPLAY_DETECTED] 企业微信票据 nonce 已使用");
        }
        SysD9ReplayGuard guard = new SysD9ReplayGuard();
        guard.setTenantId(tenantId);
        guard.setChannel(REPLAY_CHANNEL);
        guard.setNonce(cleanNonce);
        guard.setCreatedAt(LocalDateTime.now());
        try {
            replayGuardMapper.insert(guard);
        } catch (DuplicateKeyException e) {
            throw new ServiceException("[D9_REPLAY_DETECTED] 企业微信票据 nonce 已使用");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("verified", true);
        out.put("ticket", cleanTicket);
        out.put("timestamp", timestampText);
        out.put("nonce", cleanNonce);
        out.put("channel", "WECOM");
        return out;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> ackSync(String deviceId, String syncCursor, String requestKey) {
        String tenantId = support.requirePermission("system:mobile:edit");
        String key = support.requireRequestKey(requestKey);
        String dev = support.requireNonBlank(deviceId, "deviceId");
        String cursor = support.requireNonBlank(syncCursor, "syncCursor");

        SysD9MobileWorkbench existed = mapper.selectOne(new LambdaQueryWrapper<SysD9MobileWorkbench>()
                .eq(SysD9MobileWorkbench::getTenantId, tenantId)
                .eq(SysD9MobileWorkbench::getRequestKey, key)
                .last("LIMIT 1"));
        if (existed != null) {
            return ackResult(existed.getDeviceId(), existed.getSyncCursor(), true);
        }
        LocalDateTime now = LocalDateTime.now();
        SysD9MobileWorkbench row = new SysD9MobileWorkbench();
        row.setTenantId(tenantId);
        row.setDeviceId(dev);
        row.setChannel("SYNC_ACK");
        row.setEntryType("SYNC");
        row.setAggregateId(dev);
        row.setStatus("ACKED");
        row.setSyncCursor(cursor);
        row.setRequestKey(key);
        row.setCreatedBy(support.actorId());
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        try {
            mapper.insert(row);
        } catch (DuplicateKeyException e) {
            return ackResult(dev, cursor, true);
        }
        support.appendEvent("D9MobileSynced", "D9MobileWorkbench", dev, tenantId,
                Map.of("deviceId", dev, "syncCursor", cursor, "status", "ACKED", "requestKey", key));
        return ackResult(dev, cursor, false);
    }

    private Map<String, Object> ackResult(String deviceId, String syncCursor, boolean replayed) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("deviceId", deviceId);
        out.put("syncCursor", syncCursor);
        out.put("status", "ACKED");
        out.put("replayed", replayed);
        return out;
    }
}
