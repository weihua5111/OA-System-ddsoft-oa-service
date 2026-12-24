package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysNoticeEvent;
import org.flowengine.system.domain.bo.SysNoticeBo;
import org.flowengine.system.domain.vo.SysNoticeEventVo;
import org.flowengine.system.mapper.SysNoticeEventMapper;
import org.flowengine.system.service.ISysNoticeService;
import org.flowengine.system.service.NoticeGovernanceActionPort;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 公告/通知统一事件化与 AI 草稿/防自动发布治理实现。 */
@Service
@RequiredArgsConstructor
public class NoticeGovernanceActionService implements NoticeGovernanceActionPort {

    private final ISysNoticeService noticeService;
    private final SysNoticeEventMapper eventMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int publish(SysNoticeBo bo, boolean aiOriginated) {
        requirePermission("system:notice:add");
        if (aiOriginated) {
            throw new ServiceException("[NOTICE_AI_PUBLISH_FORBIDDEN] AI 只能生成草稿，发布需人工确认");
        }
        int rows = noticeService.insertNotice(bo);
        if (rows > 0) {
            appendEvent(bo.getNoticeId(), "NoticePublished", bo);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int update(SysNoticeBo bo) {
        requirePermission("system:notice:edit");
        int rows = noticeService.updateNotice(bo);
        if (rows > 0) {
            appendEvent(bo.getNoticeId(), "NoticeUpdated", bo);
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int remove(Long[] noticeIds) {
        requirePermission("system:notice:remove");
        if (noticeIds != null) {
            for (Long id : noticeIds) {
                appendEvent(id, "NoticeWithdrawn", Map.of("noticeId", id));
            }
        }
        return noticeService.deleteNoticeByIds(noticeIds);
    }

    @Override
    public SysNoticeBo draft(String title, String content, String noticeType) {
        requirePermission("system:notice:add");
        SysNoticeBo bo = new SysNoticeBo();
        bo.setNoticeTitle(title);
        bo.setNoticeContent(content);
        bo.setNoticeType(noticeType == null ? "1" : noticeType);
        bo.setStatus("0");
        bo.setRemark("AI draft: requires human review before publish");
        return bo;
    }

    @Override
    public List<SysNoticeEventVo> listEvents(Long noticeId) {
        requirePermission("system:notice:query");
        return eventMapper.selectList(new LambdaQueryWrapper<SysNoticeEvent>()
                .eq(SysNoticeEvent::getAggregateId, noticeId)
                .orderByDesc(SysNoticeEvent::getOccurredAt))
            .stream().map(e -> {
                SysNoticeEventVo vo = new SysNoticeEventVo();
                BeanUtils.copyProperties(e, vo);
                return vo;
            }).toList();
    }

    private void appendEvent(Long aggregateId, String type, Object payload) {
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysNoticeEvent event = new SysNoticeEvent();
        event.setTenantId(tenantId);
        event.setAggregateId(aggregateId);
        event.setEventType(type);
        event.setActorId(safeUserId());
        event.setPayload(toJson(payload));
        event.setOccurredAt(LocalDateTime.now());
        eventMapper.insert(event);
    }

    private String toJson(Object payload) {
        if (payload instanceof SysNoticeBo bo) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("noticeId", bo.getNoticeId());
            map.put("noticeTitle", bo.getNoticeTitle());
            map.put("noticeType", bo.getNoticeType());
            map.put("status", bo.getStatus());
            return writeJson(map);
        }
        return writeJson(payload);
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return "{}";
        }
    }

    private void requirePermission(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("未登录用户不能操作公告");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())) {
            if (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission)) {
                throw new ServiceException("[NOTICE_FORBIDDEN] 缺少权限: " + permission);
            }
        }
        TenantIsolationGuard.requireTenantId();
    }

    private Long safeUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception ignored) {
            return 0L;
        }
    }
}