package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.application.im.service.ImMailService;
import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyRuleDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyRuleVO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyVO;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.domain.model.CollabTaskNotify;
import org.flowengine.oaproject.task.domain.model.CollabTaskNotifyRule;
import org.flowengine.oaproject.task.domain.repository.CollabTaskNotifyStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskNotifyRuleStorePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 通知服务实现（B-P3-02）
 *
 * <p>核心策略：
 * 1) 合并推送：命中合并规则且存在「同用户+同 mergeKey+未读」通知时复用旧记录，仅追加计数到文案，不新增行；
 * 2) 免打扰抑制：普通级别(1)处于免打扰窗口内仅入库不推送（suppressed=true）；强级别(2)始终可推送；
 * 3) IM 同步为扩展点 {@link #syncToIm}，默认出场为日志备注，接入企微 SDK 后替换实现即可。
 *
 */
@Service
public class OaTaskNotifyServiceImpl implements OaTaskNotifyService {

    private static final Logger log = LoggerFactory.getLogger(OaTaskNotifyServiceImpl.class);
    private static final int LEVEL_STRONG = 2;

    private final CollabTaskNotifyStorePort notifyPort;
    private final CollabTaskNotifyRuleStorePort rulePort;
    private final ImMailService imMailService;

    public OaTaskNotifyServiceImpl(CollabTaskNotifyStorePort notifyPort,
                                   CollabTaskNotifyRuleStorePort rulePort,
                                   ImMailService imMailService) {
        this.notifyPort = notifyPort;
        this.rulePort = rulePort;
        this.imMailService = imMailService;
    }

    @Override
    public Long sendOne(OaTaskNotifyCreateDTO dto) {
        if (dto.createUserId() == null) {
            return null;
        }
        return persist(dto);
    }

    @Override
    public void sendBatch(List<OaTaskNotifyCreateDTO> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return;
        }
        // 审计 P3 修复：规则与未读合并通知按批次一次性预加载，消除每接收人 2 次规则查询的 N+1
        List<Long> userIds = dtos.stream().map(OaTaskNotifyCreateDTO::createUserId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Map<Long, CollabTaskNotifyRule> ruleMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (CollabTaskNotifyRule rule : rulePort.selectList(Wrappers.<CollabTaskNotifyRule>query()
                    .in("user_id", userIds))) {
                ruleMap.putIfAbsent(rule.getUserId(), rule);
            }
        }
        List<String> mergeKeys = dtos.stream().map(OaTaskNotifyCreateDTO::mergeKey)
                .filter(k -> k != null && !k.isBlank()).distinct().collect(Collectors.toList());
        Map<String, CollabTaskNotify> unreadMap = new HashMap<>();
        if (!userIds.isEmpty() && !mergeKeys.isEmpty()) {
            for (CollabTaskNotify n : notifyPort.selectList(Wrappers.<CollabTaskNotify>query()
                    .in("user_id", userIds)
                    .in("merge_key", mergeKeys)
                    .eq("read_flag", 0))) {
                unreadMap.putIfAbsent(n.getUserId() + ":" + n.getMergeKey(), n);
            }
        }
        for (OaTaskNotifyCreateDTO dto : dtos) {
            if (dto.createUserId() == null) {
                continue;
            }
            boolean suppressed = false;
            // 合并推送：命中未读同类时复用旧记录
            if (isMerged(dto, ruleMap, unreadMap)) {
                continue;
            }
            // 免打扰抑制判定
            if (isSuppressed(dto, ruleMap)) {
                suppressed = true;
            }
            persist(dto);
            // IM 同步投放（扩展点）
            syncToIm(dto, suppressed);
            // P2-14：强级别通知同步站内邮件留痕（渠道分层：站内信提速、邮件留痕）
            if (!suppressed && dto.level() != null && dto.level() >= LEVEL_STRONG) {
                sendMail(dto);
            }
        }
    }

    /** 站内邮件通道（宿主 IM 邮件能力）；失败仅记日志，不影响站内信主通道 */
    private void sendMail(OaTaskNotifyCreateDTO dto) {
        try {
            ImMail mail = new ImMail();
            mail.setTitle(dto.title());
            mail.setOverview(dto.content() == null ? "" : dto.content().substring(0, Math.min(dto.content().length(), 100)));
            mail.setContent(dto.content());
            mail.setSenderId(0L);
            mail.setSenderName("任务系统");
            mail.setStatus(ImMail.STATUS_SENT);
            // 20261206-chenweihua：必须走系统通道 sendBySystem —— 本方法在定时任务线程
            // （schedule-pool-*）里执行，没有登录上下文，走 send() 会被 requireUserId()
            // 拦成「用户未登录」，邮件从未真正投递过。
            imMailService.sendBySystem(mail, List.of(dto.createUserId()));
        } catch (Exception e) {
            log.error("[P2-14] 站内邮件投递失败 userId={}", dto.createUserId(), e);
        }
    }

    @Override
    public IPage<OaTaskNotifyVO> listMy(long userId, long pageNo, long pageSize,
                                        Integer readFlag, Integer level, String channel) {
        Page<CollabTaskNotify> page = new Page<>(pageNo, pageSize);
        notifyPort.selectPage(page, Wrappers.<CollabTaskNotify>query()
                .eq("user_id", userId)
                .eq(readFlag != null, "read_flag", readFlag)
                .eq(level != null, "level", level)
                .eq(channel != null && !channel.isBlank(), "channel", channel)
                .orderByDesc("create_time"));
        Page<OaTaskNotifyVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(page.getRecords().stream()
                .map(p -> new OaTaskNotifyVO(p.getId(), p.getTaskId(), p.getChannel(), p.getTitle(),
                        p.getContent(), p.getLevel(), p.getBizType(), p.getBizId(), p.getReadFlag(),
                        false, p.getReadTime(), p.getCreateTime()))
                .collect(Collectors.toList()));
        return result;
    }

    @Override
    public void markRead(Long userId, Long notifyId) {
        if (notifyId == null) {
            // 全部已读
            List<CollabTaskNotify> list = notifyPort.selectList(Wrappers.<CollabTaskNotify>query()
                    .eq("user_id", userId)
                    .eq("read_flag", 0));
            for (CollabTaskNotify p : list) {
                p.setReadFlag(1);
                p.setReadTime(LocalDateTime.now());
                notifyPort.updateById(p);
            }
            return;
        }
        CollabTaskNotify po = notifyPort.selectById(notifyId);
        if (po != null && po.getUserId() != null && po.getUserId().equals(userId)) {
            po.setReadFlag(1);
            po.setReadTime(LocalDateTime.now());
            notifyPort.updateById(po);
        }
    }

    @Override
    public List<OaTaskNotifyRuleVO> listRule(Long userId) {
        return rulePort.selectList(Wrappers.<CollabTaskNotifyRule>query()
                        .eq(userId != null, "user_id", userId))
                .stream().map(r -> new OaTaskNotifyRuleVO(r.getId(), r.getUserId(), r.getChannel(),
                        r.getDndStart(), r.getDndEnd(), r.getAdvanceDays(), r.getMergeFlag(), r.getEnabled()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveRule(OaTaskNotifyRuleDTO dto, Long userId) {
        CollabTaskNotifyRule po;
        if (dto.ruleId() != null) {
            po = rulePort.selectById(dto.ruleId());
            if (po == null) {
                po = rulePort.create();
            }
        } else {
            po = rulePort.create();
        }
        Long targetUser = dto.setUserId() != null ? dto.setUserId() : userId;
        po.setUserId(targetUser);
        po.setChannel(dto.channel() == null ? "system" : dto.channel());
        po.setDndStart(dto.dndStart());
        po.setDndEnd(dto.dndEnd());
        po.setAdvanceDays(dto.advanceDays() == null ? 0 : dto.advanceDays());
        po.setMergeFlag(dto.mergeFlag() == null ? 1 : dto.mergeFlag());
        po.setEnabled(dto.enabled() == null ? 1 : dto.enabled());
        if (po.getId() == null) {
            po.setCreateBy(userId);
            po.setCreateTime(LocalDateTime.now());
            rulePort.insert(po);
        } else {
            rulePort.updateById(po);
        }
    }

    @Override
    public void syncToIm(OaTaskNotifyCreateDTO dto, boolean suppressed) {
        // 扩展点默认实现：仅记录日志，不投递。
        // 接入企业微信/IM 消息 SDK 时，注入强实现覆盖本方法即可实现多渠道触达。
        log.info("[B-P3-02] IM sync skipped. userId={}, title={}, suppressed={}",
                dto.createUserId(), dto.title(), suppressed);
    }

    // ==================== 内部逻辑 ====================

    /** 合并推送判定：命中批次预加载的未读同类记录则复用，不新增。 */
    private boolean isMerged(OaTaskNotifyCreateDTO dto, Map<Long, CollabTaskNotifyRule> ruleMap,
                             Map<String, CollabTaskNotify> unreadMap) {
        CollabTaskNotifyRule rule = ruleMap.get(dto.createUserId());
        if (rule == null || rule.getMergeFlag() == null || rule.getMergeFlag() != 1
                || dto.mergeKey() == null || dto.mergeKey().isBlank()) {
            return false;
        }
        CollabTaskNotify first = unreadMap.get(dto.createUserId() + ":" + dto.mergeKey());
        if (first == null) {
            return false;
        }
        first.setContent(first.getContent() == null ? dto.content() + "\n(合并N条)"
                : first.getContent() + "\n" + dto.content());
        notifyPort.updateById(first);
        return true;
    }

    /** 免打扰抑制判定：普通级别在免打扰窗口内被抑制。 */
    private boolean isSuppressed(OaTaskNotifyCreateDTO dto, Map<Long, CollabTaskNotifyRule> ruleMap) {
        if (dto.level() != null && dto.level() >= LEVEL_STRONG) {
            return false;
        }
        CollabTaskNotifyRule rule = ruleMap.get(dto.createUserId());
        if (rule == null || rule.getEnabled() == null || rule.getEnabled() != 1
                || rule.getDndStart() == null || rule.getDndEnd() == null) {
            return false;
        }
        LocalTime now = LocalTime.now();
        LocalTime start = rule.getDndStart();
        LocalTime end = rule.getDndEnd();
        if (start.equals(end)) {
            return false;
        }
        // 支持跨天窗口
        if (start.isBefore(end)) {
            return !now.isBefore(start) && !now.isAfter(end);
        }
        return !now.isBefore(start) || !now.isAfter(end);
    }

    private Long persist(OaTaskNotifyCreateDTO dto) {
        CollabTaskNotify po = notifyPort.create();
        po.setUserId(dto.createUserId());
        po.setTaskId(dto.createTaskId());
        po.setChannel(dto.channel() == null ? "system" : dto.channel());
        po.setTitle(dto.title());
        po.setContent(dto.content());
        po.setLevel(dto.level() == null ? 1 : dto.level());
        po.setBizType(dto.bizType());
        po.setBizId(dto.bizId());
        po.setMergeKey(dto.mergeKey());
        po.setReadFlag(0);
        po.setCreateTime(LocalDateTime.now());
        notifyPort.insert(po);
        return po.getId();
    }
}