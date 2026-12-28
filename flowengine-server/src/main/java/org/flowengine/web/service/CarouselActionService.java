package org.flowengine.web.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.carousel.dto.CarouselAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageUpdateDTO;
import org.flowengine.application.carousel.dto.CarouselListVO;
import org.flowengine.application.carousel.dto.CarouselUpdateDTO;
import org.flowengine.application.carousel.dto.CarouselVO;
import org.flowengine.application.carousel.port.CarouselActionPort;
import org.flowengine.application.carousel.service.CarouselApplicationService;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.domain.event.AiEventOutbox;
import org.flowengine.domain.event.AiEventOutbox.OutboxMessage;
import org.flowengine.system.domain.SysD2AiProjection;
import org.flowengine.system.service.impl.D2ActionSupport;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 门户轮播图 Action 的领域服务统一入口（PORTAL-CAROUSEL）。
 *
 * <p>传统 REST（{@code CarouselController}）与 Action Gateway（{@code CarouselActionExtension}）
 * 共用本端口：读写全部委派既有确定性应用服务 {@link CarouselApplicationService}，
 * 不复制查询/写入逻辑、不直写 Mapper/Repository。
 *
 * <p>写操作在事务内写 {@code ai_outbox_event}（EventEnvelope，含 eventId/event/occurredAt/tenantId/
 * aggregateId/correlationId/body），失败整体回滚；权限与租户通过 {@link D2ActionSupport} /
 * {@link TenantIsolationGuard} fail-closed 校验。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CarouselActionService implements CarouselActionPort {

    private static final String PERM_MANAGE = "carousel:manage";
    private static final String AGG_CAROUSEL = "Carousel";
    private static final String AGG_IMAGE = "CarouselImage";

    private final CarouselApplicationService carouselService;
    private final D2ActionSupport support;
    private final ObjectProvider<AiEventOutbox> outboxProvider;
    private final ObjectMapper objectMapper;

    // ==================== QUERY（L0，只读，无事件） ====================

    @Override
    public Map<String, Object> list(String name, Integer status) {
        requireAuthenticatedTenant();
        List<CarouselListVO> rows = carouselService.findList(blankToNull(name), status);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", rows);
        out.put("count", rows.size());
        out.put("pageNum", 1);
        out.put("pageSize", rows.size());
        out.put("dataReady", !rows.isEmpty());
        if (rows.isEmpty()) {
            out.put("notice", "暂无轮播图数据");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_CAROUSEL, "sys_carousel", "carousel.list")));
        return out;
    }

    @Override
    public Map<String, Object> detail(Long id) {
        requireAuthenticatedTenant();
        if (id == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        CarouselVO vo = carouselService.getDetail(id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item", vo);
        out.put("dataReady", vo != null);
        if (vo == null) {
            out.put("notice", "轮播图不存在");
        }
        out.put("sourceRefs", List.of(sourceRef(AGG_CAROUSEL, "sys_carousel", "carousel.detail")));
        return out;
    }

    // ==================== COMMAND（L2/L4 写操作，同事务写 ai_outbox_event） ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(CarouselAddDTO dto, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (dto == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少新增轮播图参数");
        }
        requireText(dto.getName(), "name");
        if (dto.getStyleId() == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: styleId");
        }
        if (dto.getStyleId() < 1 || dto.getStyleId() > 4) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] styleId 必须为 1~4");
        }
        if (dto.getDisplayTime() != null && dto.getDisplayTime() <= 0) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] displayTime 必须大于 0");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("name", dto.getName());
            preview.put("styleId", dto.getStyleId());
            preview.put("autoPlay", dto.getAutoPlay());
            preview.put("displayTime", dto.getDisplayTime());
            return dryRunPreview("carousel.create", null, preview);
        }
        Long id = carouselService.add(dto, actorId());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("name", dto.getName());
        result.put("styleId", dto.getStyleId());
        result.put("created", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(id));
        body.put("name", dto.getName());
        body.put("styleId", dto.getStyleId());
        appendOutbox("CarouselCreated", AGG_CAROUSEL, String.valueOf(id), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.create", String.valueOf(id), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(CarouselUpdateDTO dto, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (dto == null || dto.getId() == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        if (dto.getStatus() != null && dto.getStatus() != 0 && dto.getStatus() != 1) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] status 只能为 0 或 1");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("id", dto.getId());
            preview.put("status", dto.getStatus());
            return dryRunPreview("carousel.update", String.valueOf(dto.getId()), preview);
        }
        boolean ok = carouselService.update(dto, actorId());
        if (!ok) {
            return notFound("updated");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", dto.getId());
        result.put("updated", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(dto.getId()));
        body.put("name", dto.getName());
        body.put("status", dto.getStatus());
        appendOutbox("CarouselUpdated", AGG_CAROUSEL, String.valueOf(dto.getId()), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.update", String.valueOf(dto.getId()), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> delete(Long id, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (id == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            return dryRunPreview("carousel.delete", String.valueOf(id), Map.of("id", id));
        }
        boolean ok = carouselService.deleteById(id);
        if (!ok) {
            return notFound("deleted");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("deleted", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(id));
        body.put("logicalDelete", true);
        appendOutbox("CarouselDeleted", AGG_CAROUSEL, String.valueOf(id), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.delete", String.valueOf(id), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateStatus(Long id, Integer status, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (id == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] status 只能为 0 或 1");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            return dryRunPreview("carousel.update", String.valueOf(id), Map.of("id", id, "status", status));
        }
        boolean ok = carouselService.updateStatus(id, status);
        if (!ok) {
            return notFound("updated");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("status", status);
        result.put("updated", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(id));
        body.put("status", status);
        appendOutbox("CarouselUpdated", AGG_CAROUSEL, String.valueOf(id), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.status", String.valueOf(id), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addImage(CarouselImageAddDTO dto, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (dto == null || dto.getCarouselId() == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: carouselId");
        }
        requireText(dto.getImageUrl(), "imageUrl");
        if (dto.getOpenMode() != null && !"current".equals(dto.getOpenMode()) && !"new".equals(dto.getOpenMode())) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] openMode 只能为 current 或 new");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("carouselId", dto.getCarouselId());
            preview.put("imageUrl", dto.getImageUrl());
            return dryRunPreview("carousel.image.add", String.valueOf(dto.getCarouselId()), preview);
        }
        Long id = carouselService.addImage(dto, actorId());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("carouselId", dto.getCarouselId());
        result.put("added", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(id));
        body.put("carouselId", String.valueOf(dto.getCarouselId()));
        body.put("imageUrl", dto.getImageUrl());
        appendOutbox("CarouselImageAdded", AGG_IMAGE, String.valueOf(id), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.image.add", String.valueOf(id), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateImage(CarouselImageUpdateDTO dto, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (dto == null || dto.getId() == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        if (dto.getOpenMode() != null && !"current".equals(dto.getOpenMode()) && !"new".equals(dto.getOpenMode())) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] openMode 只能为 current 或 new");
        }
        if (dto.getStatus() != null && dto.getStatus() != 0 && dto.getStatus() != 1) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] status 只能为 0 或 1");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            Map<String, Object> preview = new LinkedHashMap<>();
            preview.put("id", dto.getId());
            preview.put("status", dto.getStatus());
            return dryRunPreview("carousel.image.update", String.valueOf(dto.getId()), preview);
        }
        boolean ok = carouselService.updateImage(dto, actorId());
        if (!ok) {
            return notFound("updated");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", dto.getId());
        result.put("updated", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(dto.getId()));
        body.put("status", dto.getStatus());
        body.put("sortOrder", dto.getSortOrder());
        appendOutbox("CarouselImageUpdated", AGG_IMAGE, String.valueOf(dto.getId()), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.image.update", String.valueOf(dto.getId()), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> deleteImage(Long id, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (id == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: id");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            return dryRunPreview("carousel.image.delete", String.valueOf(id), Map.of("id", id));
        }
        boolean ok = carouselService.deleteImage(id);
        if (!ok) {
            return notFound("deleted");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("deleted", true);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", String.valueOf(id));
        body.put("logicalDelete", true);
        appendOutbox("CarouselImageDeleted", AGG_IMAGE, String.valueOf(id), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.image.delete", String.valueOf(id), result, key);
        return support.result(result, row, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> sortImages(Long carouselId, List<Long> imageIds, String requestKey, boolean dryRun) {
        String tenantId = requireWriteTenant();
        if (carouselId == null) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: carouselId");
        }
        if (imageIds == null || imageIds.isEmpty()) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 图片ID列表不能为空");
        }
        if (imageIds.stream().anyMatch(java.util.Objects::isNull)) {
            throw new ServiceException("[CAROUSEL_PARAM_INVALID] 图片ID列表不能包含空值");
        }
        String key = trimToNull(requestKey);
        if (key != null) {
            SysD2AiProjection replay = support.findReplay(tenantId, key);
            if (replay != null) {
                return support.result(support.readJson(replay.getPayloadJson()), replay, true);
            }
        }
        if (dryRun) {
            return dryRunPreview("carousel.image.sort", String.valueOf(carouselId),
                    Map.of("carouselId", carouselId, "imageIds", imageIds));
        }
        boolean ok = carouselService.sortImages(carouselId, imageIds);
        if (!ok) {
            return notFound("sorted");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("carouselId", carouselId);
        result.put("sorted", true);
        result.put("imageCount", imageIds.size());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("carouselId", String.valueOf(carouselId));
        body.put("imageIds", imageIds);
        appendOutbox("CarouselImageSorted", AGG_CAROUSEL, String.valueOf(carouselId), tenantId, body);
        SysD2AiProjection row = recordProjection(tenantId, "carousel.image.sort", String.valueOf(carouselId), result, key);
        return support.result(result, row, false);
    }

    // ==================== 内部工具：鉴权 / Outbox / 幂等 ====================

    /** 读动作口径与经典 GET /carousel/list|detail 一致：全局登录后登录用户可读，租户上下文必须存在。 */
    private String requireAuthenticatedTenant() {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("[CAROUSEL_UNAUTHENTICATED] 未登录用户不能访问轮播图能力");
        }
        return TenantIsolationGuard.requireTenantId();
    }

    /** 写动作与经典 @SaCheckPermission("carousel:manage") 同源：权限校验 + 租户上下文 fail-closed。 */
    private String requireWriteTenant() {
        return support.requirePermission(PERM_MANAGE);
    }

    private String actorId() {
        Long actor = support.actorId();
        if (actor != null) {
            return String.valueOf(actor);
        }
        try {
            String userId = LoginHelper.getUserIdStr();
            if (userId != null && !userId.isBlank()) {
                return userId;
            }
        } catch (Exception ignored) {
            // 由上层登录态校验兜底，此处仅取审计主体标识
        }
        return "system";
    }

    private SysD2AiProjection recordProjection(String tenantId, String action, String bizRef,
                                               Map<String, Object> result, String key) {
        if (key == null) {
            return null;
        }
        return support.record(tenantId, support.actorId(), action, bizRef, support.writeJson(result), key);
    }

    private void appendOutbox(String eventType, String aggregateType, String aggregateId,
                              String tenantId, Map<String, Object> body) {
        AiEventOutbox outbox = outboxProvider == null ? null : outboxProvider.getIfAvailable();
        if (outbox == null) {
            throw new ServiceException("[CAROUSEL_OUTBOX_UNAVAILABLE] Outbox 未装配，写操作拒绝提交");
        }
        String eventId = UUID.randomUUID().toString();
        String trace = MDC.get("traceId");
        String correlationId = trace == null || trace.isBlank() ? eventId : trace;
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("eventId", eventId);
        envelope.put("event", eventType);
        envelope.put("occurredAt", LocalDateTime.now().toString());
        envelope.put("tenantId", tenantId);
        envelope.put("aggregateId", aggregateId);
        envelope.put("correlationId", correlationId);
        if (trace != null && !trace.isBlank()) {
            envelope.put("traceId", trace);
        }
        envelope.put("body", body);
        String json;
        try {
            json = objectMapper.writeValueAsString(envelope);
        } catch (Exception e) {
            throw new ServiceException("[CAROUSEL_EVENT_SERIALIZE_FAILED] Outbox 事件序列化失败: " + eventType);
        }
        outbox.append(new OutboxMessage(eventId, eventType, aggregateType, aggregateId,
                tenantId, aggregateId, json));
    }

    private static Map<String, Object> dryRunPreview(String action, String targetId, Map<String, Object> args) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dryRun", true);
        out.put("valid", true);
        out.put("action", action);
        out.put("targetId", targetId);
        out.put("args", args);
        out.put("applied", false);
        return out;
    }

    private static Map<String, Object> notFound(String flag) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put(flag, false);
        return out;
    }

    private static Map<String, Object> sourceRef(String objectType, String table, String action) {
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("objectType", objectType);
        ref.put("table", table);
        ref.put("action", action);
        return ref;
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new ServiceException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: " + field);
        }
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String trimToNull(String value) {
        return blankToNull(value);
    }
}
