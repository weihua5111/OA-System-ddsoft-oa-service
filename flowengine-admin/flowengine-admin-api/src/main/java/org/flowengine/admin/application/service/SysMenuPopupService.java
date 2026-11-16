package org.flowengine.admin.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysMenuExtend;
import org.flowengine.admin.infrastructure.mapper.SysMenuExtendMapper;
import org.flowengine.admin.infrastructure.mapper.SysMenuPopupStatMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 菜单访问弹框判定与限次
 *
 * <p>依赖：sys_menu_extend（弹框配置存 ext_data）、sys_menu_popup_stat（限次计数）。</p>
 * <p>被依赖：MenuCompatController 的 /fe/sys/menu/popup/check。</p>
 * <p>约束：计数一律在本次请求内原子完成；「每次访问」不落库，避免无意义写入。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysMenuPopupService {

    /** 仅保留最近 8 天的按天计数：周/月/日策略只读当天键，更早的行不再有人查询 */
    private static final int STAT_KEEP_DAYS = 8;

    private final SysMenuExtendMapper menuExtendMapper;
    private final SysMenuPopupStatMapper popupStatMapper;
    private final ObjectMapper objectMapper;

    /**
     * 判断本次访问是否弹出，并在需要限次时写入计数。
     *
     * @param menuId 菜单节点 ID
     * @param userId 当前登录用户 ID
     * @return show=true 时附带 text/url/autoClose；不弹时只返回 show=false
     */
    public Map<String, Object> check(Long menuId, Long userId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("show", false);
        if (menuId == null || userId == null) {
            return result;
        }

        SysMenuExtend ext = menuExtendMapper.selectByMenuId(menuId);
        if (ext == null || ext.getExtData() == null || ext.getExtData().isBlank()) {
            return result;
        }
        Map<String, Object> config = parseExtData(ext.getExtData());
        // 前端开关存 '1'/'0'，库里历史值可能是数字，统一按字符串比较
        if (!"1".equals(readText(config, "popupEnable"))) {
            return result;
        }

        boolean show = resolveShow(config, menuId, userId);
        if (!show) {
            return result;
        }

        result.put("show", true);
        result.put("text", readText(config, "popupText"));
        result.put("url", readText(config, "popupUrl"));
        result.put("autoClose", readInt(config, "popupAutoClose", 5));
        return result;
    }

    /**
     * 按策略判断本次是否弹。限次策略的写入与判定放在同一方法内，
     * 保证「判断通过」与「次数已记录」不会出现只做一半的状态。
     */
    private boolean resolveShow(Map<String, Object> config, Long menuId, Long userId) {
        LocalDate today = LocalDate.now();
        String strategy = readText(config, "popupStrategy");

        switch (strategy) {
            case "every":
                // 每次访问都弹，不需要计数
                return true;
            case "weekly": {
                // 只在选定的星期几当天弹，且当天只弹第一次
                if (today.getDayOfWeek().getValue() != readInt(config, "popupWeekday", 1)) {
                    return false;
                }
                return countTodayFirst(menuId, userId, today);
            }
            case "monthly": {
                // 只在选定的日期当天弹，且当天只弹第一次；该月没有这一天（如 2 月 30 日）则不弹
                if (today.getDayOfMonth() != readInt(config, "popupMonthDay", 1)) {
                    return false;
                }
                return countTodayFirst(menuId, userId, today);
            }
            case "daily": {
                int limit = readInt(config, "popupLimit", 1);
                if (limit <= 0) {
                    return false;
                }
                int count = popupStatMapper.upsertAndCount(menuId, userId, today.toString());
                cleanupExpired(menuId, userId, count, today);
                return count <= limit;
            }
            case "total": {
                int limit = readInt(config, "popupLimit", 1);
                if (limit <= 0) {
                    return false;
                }
                // total 键不参与过期清理，代表菜单启用弹框以来的累计次数
                int count = popupStatMapper.upsertAndCount(menuId, userId, "total");
                return count <= limit;
            }
            default:
                return false;
        }
    }

    /** 当天首次访问才弹：自增结果为 1 说明本次是当天第一次 */
    private boolean countTodayFirst(Long menuId, Long userId, LocalDate today) {
        int count = popupStatMapper.upsertAndCount(menuId, userId, today.toString());
        cleanupExpired(menuId, userId, count, today);
        return count == 1;
    }

    /** 只在当天首次访问时清理，避免每次访问都多一条 DELETE */
    private void cleanupExpired(Long menuId, Long userId, int count, LocalDate today) {
        if (count == 1) {
            popupStatMapper.deleteExpiredDateKeys(menuId, userId, today.minusDays(STAT_KEEP_DAYS).toString());
        }
    }

    private Map<String, Object> parseExtData(String extDataJson) {
        try {
            return objectMapper.readValue(extDataJson, new TypeReference<LinkedHashMap<String, Object>>() {});
        } catch (Exception e) {
            log.warn("[MenuPopup] extData 解析失败，按不配置弹框处理: menu_extend extData={}", extDataJson, e);
            return new LinkedHashMap<>();
        }
    }

    private String readText(Map<String, Object> config, String key) {
        Object value = config.get(key);
        return value == null ? "" : value.toString().trim();
    }

    private int readInt(Map<String, Object> config, String key, int defaultValue) {
        Object value = config.get(key);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
