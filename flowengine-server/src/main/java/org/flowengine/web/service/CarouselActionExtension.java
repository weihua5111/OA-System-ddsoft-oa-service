package org.flowengine.web.service;

import org.flowengine.application.carousel.dto.CarouselAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageUpdateDTO;
import org.flowengine.application.carousel.dto.CarouselUpdateDTO;
import org.flowengine.application.carousel.port.CarouselActionPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 门户轮播图 AI 原生 Action 契约的执行器扩展（PORTAL-CAROUSEL）。
 *
 * <p>只做参数归一化并委派确定性领域端口 {@link CarouselActionPort}。
 * 权限、Schema、风险、HITL、幂等、审计与事件由 Action Gateway 闸门与领域服务承担；
 * 本类不写 SQL、不改业务表、不吞异常、不伪造成功。
 */
@Component
public class CarouselActionExtension implements ActionExecutorExtension {

    private static final Set<String> SUPPORTED = Set.of(
            "carousel.list", "carousel.detail", "carousel.create", "carousel.update", "carousel.delete",
            "carousel.image.add", "carousel.image.update", "carousel.image.delete", "carousel.image.sort");

    private final ObjectProvider<CarouselActionPort> port;

    public CarouselActionExtension(ObjectProvider<CarouselActionPort> port) {
        this.port = port;
    }

    @Override
    public boolean supports(String actionCode) {
        return actionCode != null && SUPPORTED.contains(actionCode);
    }

    @Override
    public Map<String, Object> execute(String actionCode, Map<String, Object> args, String tenantId, Long userId) {
        Map<String, Object> a = args == null ? Map.of() : args;
        CarouselActionPort p = require(actionCode);
        return switch (actionCode) {
            case "carousel.list" -> p.list(optText(a, "name"), optInt(a, "status"));
            case "carousel.detail" -> p.detail(reqLong(a, "id"));
            case "carousel.create" -> p.create(toAddDTO(a), optText(a, "requestKey"), false);
            case "carousel.update" -> p.update(toUpdateDTO(a), optText(a, "requestKey"), false);
            case "carousel.delete" -> p.delete(reqLong(a, "id"), optText(a, "requestKey"), false);
            case "carousel.image.add" -> p.addImage(toImageAddDTO(a), optText(a, "requestKey"), false);
            case "carousel.image.update" -> p.updateImage(toImageUpdateDTO(a), optText(a, "requestKey"), false);
            case "carousel.image.delete" -> p.deleteImage(reqLong(a, "id"), optText(a, "requestKey"), false);
            case "carousel.image.sort" -> p.sortImages(reqLong(a, "carouselId"), longList(a, "imageIds"),
                    optText(a, "requestKey"), false);
            default -> throw new IllegalArgumentException("[CAROUSEL_UNSUPPORTED_ACTION] 未支持的轮播图 action: " + actionCode);
        };
    }

    private CarouselActionPort require(String actionCode) {
        CarouselActionPort target = port == null ? null : port.getIfAvailable();
        if (target == null) {
            throw new IllegalStateException("[CAROUSEL_PORT_UNAVAILABLE] 领域端口未装配: CarouselActionPort");
        }
        if (actionCode == null || !SUPPORTED.contains(actionCode)) {
            throw new IllegalArgumentException("[CAROUSEL_UNSUPPORTED_ACTION] 未支持的轮播图 action: " + actionCode);
        }
        return target;
    }

    private static CarouselAddDTO toAddDTO(Map<String, Object> a) {
        CarouselAddDTO dto = new CarouselAddDTO();
        dto.setName(reqText(a, "name"));
        dto.setStyleId(reqInt(a, "styleId"));
        dto.setGridColumns(optInt(a, "gridColumns"));
        Boolean autoPlay = optBool(a, "autoPlay");
        if (autoPlay != null) {
            dto.setAutoPlay(autoPlay);
        }
        Integer displayTime = optInt(a, "displayTime");
        if (displayTime != null) {
            dto.setDisplayTime(displayTime);
        }
        dto.setTransitionSpeed(optDecimal(a, "transitionSpeed"));
        dto.setRemark(optText(a, "remark"));
        return dto;
    }

    private static CarouselUpdateDTO toUpdateDTO(Map<String, Object> a) {
        CarouselUpdateDTO dto = new CarouselUpdateDTO();
        dto.setId(reqLong(a, "id"));
        dto.setName(optText(a, "name"));
        dto.setStyleId(optInt(a, "styleId"));
        dto.setGridColumns(optInt(a, "gridColumns"));
        dto.setAutoPlay(optBool(a, "autoPlay"));
        dto.setDisplayTime(optInt(a, "displayTime"));
        dto.setTransitionSpeed(optDecimal(a, "transitionSpeed"));
        dto.setStatus(optInt(a, "status"));
        dto.setRemark(optText(a, "remark"));
        return dto;
    }

    private static CarouselImageAddDTO toImageAddDTO(Map<String, Object> a) {
        CarouselImageAddDTO dto = new CarouselImageAddDTO();
        dto.setCarouselId(reqLong(a, "carouselId"));
        dto.setImageUrl(reqText(a, "imageUrl"));
        dto.setDescription(optText(a, "description"));
        Boolean showDescription = optBool(a, "showDescription");
        if (showDescription != null) {
            dto.setShowDescription(showDescription);
        }
        dto.setLinkUrl(optText(a, "linkUrl"));
        String openMode = optText(a, "openMode");
        if (openMode != null) {
            dto.setOpenMode(openMode);
        }
        dto.setSortOrder(optInt(a, "sortOrder"));
        return dto;
    }

    private static CarouselImageUpdateDTO toImageUpdateDTO(Map<String, Object> a) {
        CarouselImageUpdateDTO dto = new CarouselImageUpdateDTO();
        dto.setId(reqLong(a, "id"));
        dto.setImageUrl(optText(a, "imageUrl"));
        dto.setDescription(optText(a, "description"));
        dto.setShowDescription(optBool(a, "showDescription"));
        dto.setLinkUrl(optText(a, "linkUrl"));
        dto.setOpenMode(optText(a, "openMode"));
        dto.setSortOrder(optInt(a, "sortOrder"));
        dto.setStatus(optInt(a, "status"));
        return dto;
    }

    private static boolean isMissing(Object v) {
        return v == null || (v instanceof String s && s.isBlank());
    }

    private static String optText(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? null : s;
    }

    private static String reqText(Map<String, Object> a, String key) {
        String s = optText(a, key);
        if (s == null) {
            throw new IllegalArgumentException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return s;
    }

    private static Long reqLong(Map<String, Object> a, String key) {
        Long value = optLong(a, key);
        if (value == null) {
            throw new IllegalArgumentException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return value;
    }

    private static Long optLong(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[CAROUSEL_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Integer reqInt(Map<String, Object> a, String key) {
        Integer value = optInt(a, key);
        if (value == null) {
            throw new IllegalArgumentException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        return value;
    }

    private static Integer optInt(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[CAROUSEL_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static Boolean optBool(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(v).trim().toLowerCase();
        if ("true".equals(s) || "1".equals(s)) {
            return Boolean.TRUE;
        }
        if ("false".equals(s) || "0".equals(s)) {
            return Boolean.FALSE;
        }
        throw new IllegalArgumentException("[CAROUSEL_PARAM_INVALID] 字段必须为布尔值: " + key);
    }

    private static BigDecimal optDecimal(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (isMissing(v)) {
            return null;
        }
        try {
            return new BigDecimal(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("[CAROUSEL_PARAM_INVALID] 字段必须为数字: " + key, e);
        }
    }

    private static List<Long> longList(Map<String, Object> a, String key) {
        Object v = a.get(key);
        if (!(v instanceof List<?> raw)) {
            throw new IllegalArgumentException("[CAROUSEL_PARAM_REQUIRED] 缺少必填参数: " + key);
        }
        List<Long> out = new ArrayList<>();
        for (Object item : raw) {
            if (item == null || (item instanceof String s && s.isBlank())) {
                throw new IllegalArgumentException("[CAROUSEL_PARAM_INVALID] 列表不能包含空值: " + key);
            }
            if (item instanceof Number n) {
                out.add(n.longValue());
            } else {
                try {
                    out.add(Long.parseLong(String.valueOf(item).trim()));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("[CAROUSEL_PARAM_INVALID] 列表项必须为数字: " + key, e);
                }
            }
        }
        return out;
    }
}
