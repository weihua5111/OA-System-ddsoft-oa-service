package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PortalConfigVO;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 门户配置级联合并器。
 * 20261007-chenweihua：实现白标能力的核心——把「本级 → 父级 → 形态默认档」三层配置合成一份最终值。
 *
 * <p><b>为什么必须由后端合并而不能交给前端</b>：同一套回退规则若在前端也写一遍就有两处实现，
 * 改一次规则要记得改两个地方，漏改的那处表现为「子门户字体对、父门户圆角不对」这类局部不一致。
 * 合并只在后端发生一次，前端拿到的永远是已定稿的最终值。
 *
 * <p><b>逐字段回退而非整对象回退</b>：子门户只配了 Logo 和主色，字体圆角应从父级继承，
 * 而不是整块主题被父级覆盖。因此标量字段按字段判空合并，集合字段按整体替换——
 * 子门户配了两张轮播图就期望只看到这两张，看到父级的图反而会以为配没生效。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PortalConfigAssembler {

    private final FeRsvPortalRepository portalRepository;
    private final ObjectMapper objectMapper;

    /** 级联层数上限。parent_id 来自后台配置，配成环时靠它兜底，避免无界循环打满线程 */
    private static final int MAX_CASCADE_DEPTH = 10;

    /** 字段类型标识，仅用于解析失败时的日志定位，让运维能直接看出是哪个字段坏了 */
    private static final String F_COLOR_TOKENS = "colorTokens";
    private static final String F_BANNER_URLS = "bannerUrls";
    private static final String F_QUICK_ENTRIES = "quickEntries";
    private static final String F_LAYOUT_BLOCKS = "layoutBlocks";
    private static final String F_NAV_LABELS = "navLabels";
    private static final String F_ACTION_LABELS = "actionLabels";
    private static final String F_STATUS_LABELS = "statusLabels";

    /**
     * 按 portalKey 组装最终门户配置。
     *
     * @param portalKey 门户标识
     * @return 已合并完毕的配置；门户不存在返回 null，由调用方决定回落还是报错
     */
    public PortalConfigVO assembleByKey(String portalKey) {
        FeRsvPortal portal = portalRepository.selectByPortalKey(portalKey);
        return portal == null ? null : assemble(portal);
    }

    /**
     * 组装指定门户的最终配置。
     *
     * @param portal 门户实体
     * @return 已合并完毕的门户配置
     */
    public PortalConfigVO assemble(FeRsvPortal portal) {
        List<FeRsvPortal> chain = buildCascadeChain(portal);

        PortalConfigVO vo = new PortalConfigVO();
        vo.setPortalKey(portal.getPortalKey());
        vo.setBizForm(portal.getBizForm());
        // siteName 未配时回落到门户管理名：管理时至少得起个名，页面上没标题会显得像坏掉了
        vo.setSiteName(pick(chain, FeRsvPortal::getSiteName, FeRsvPortal::getName));
        vo.setSiteSubtitle(pick(chain, FeRsvPortal::getSiteSubtitle));
        vo.setLogoUrl(pick(chain, FeRsvPortal::getLogoUrl));
        vo.setLogoDarkUrl(pick(chain, FeRsvPortal::getLogoDarkUrl));
        vo.setFaviconUrl(pick(chain, FeRsvPortal::getFaviconUrl));

        vo.setBrandColor(pick(chain, FeRsvPortal::getBrandColor));
        vo.setAccentColor(pick(chain, FeRsvPortal::getAccentColor));
        vo.setColorTokens(readMap(pick(chain, FeRsvPortal::getColorTokens), F_COLOR_TOKENS, portal.getId()));
        vo.setThemeMode(pick(chain, FeRsvPortal::getThemeMode));
        vo.setFontFamily(pick(chain, FeRsvPortal::getFontFamily));
        vo.setRadiusStyle(pick(chain, FeRsvPortal::getRadiusStyle));
        vo.setDensity(pick(chain, FeRsvPortal::getDensity));

        vo.setHeroTitle(pick(chain, FeRsvPortal::getHeroTitle));
        vo.setHeroSubtitle(pick(chain, FeRsvPortal::getHeroSubtitle));
        vo.setNoticeText(pick(chain, FeRsvPortal::getNoticeText));
        // 集合字段整体替换而非逐项合并，理由见类注释
        vo.setBannerUrls(readStringList(pick(chain, FeRsvPortal::getBannerUrls), F_BANNER_URLS, portal.getId()));
        vo.setQuickEntries(readQuickEntries(pick(chain, FeRsvPortal::getQuickEntries), portal.getId()));
        vo.setLayoutBlocks(readLayoutBlocks(pick(chain, FeRsvPortal::getLayoutBlocks), portal.getId()));

        // 文案表逐键合并：子门户只想改「我的预约」一个词，不该被迫复制整张文案表
        vo.setNavLabels(mergeLabels(chain, FeRsvPortal::getNavLabels, F_NAV_LABELS));
        vo.setActionLabels(mergeLabels(chain, FeRsvPortal::getActionLabels, F_ACTION_LABELS));
        vo.setStatusLabels(readStatusLabels(pick(chain, FeRsvPortal::getStatusLabels), F_STATUS_LABELS, portal.getId()));

        return vo;
    }

    /**
     * 逐字段回退取值：沿级联链自本级向上找第一个有值的字段。
     *
     * @param chain   级联链，索引 0 为本级
     * @param getters 依次尝试的取值器
     * @param <T>     值类型
     * @return 第一个非空值，全链皆空返回 null
     */
    @SafeVarargs
    private final <T> T pick(List<FeRsvPortal> chain, Function<FeRsvPortal, T>... getters) {
        for (FeRsvPortal level : chain) {
            for (Function<FeRsvPortal, T> getter : getters) {
                T value = getter.apply(level);
                if (isFilled(value)) {
                    return value;
                }
            }
        }
        return null;
    }

    /**
     * 文案表按键合并，越靠近本级优先级越高。
     *
     * @param chain  级联链
     * @param reader 读取该层文案 JSON 的取值器
     * @param field  字段名，仅用于日志
     * @return 合并后的文案表
     */
    private Map<String, String> mergeLabels(List<FeRsvPortal> chain,
                                            Function<FeRsvPortal, String> reader,
                                            String field) {
        Map<String, String> merged = new LinkedHashMap<>();
        // 自链尾向链首遍历让本级覆盖父级；LinkedHashMap 保留插入序，
        // 父级键先写入使顺序稳定，不会因本级增删键而让整个下拉列表重排
        for (int i = chain.size() - 1; i >= 0; i--) {
            FeRsvPortal level = chain.get(i);
            merged.putAll(readMap(reader.apply(level), field, level.getId()));
        }
        return merged;
    }

    /**
     * 构建级联链：本级 → 父级 → 祖父级。
     * 带环检测：后台把父级配成自身或配成子孙会形成环，无检测会直接死循环打满线程。
     *
     * @param portal 本级门户
     * @return 级联链，索引 0 是本级
     */
    private List<FeRsvPortal> buildCascadeChain(FeRsvPortal portal) {
        List<FeRsvPortal> chain = new ArrayList<>();
        Map<Long, Boolean> visited = new HashMap<>();
        FeRsvPortal current = portal;
        while (current != null && chain.size() < MAX_CASCADE_DEPTH) {
            if (visited.putIfAbsent(current.getId(), Boolean.TRUE) != null) {
                // 配成环不算致命：降级为「忽略环之后的层级」并保留已合并出的结果，
                // 比抛异常让整个门户打不开要好——管理员配错了自己还得能进后台改
                log.warn("门户级联存在环，id={} 重复出现，级联在此截断", current.getId());
                break;
            }
            chain.add(current);
            current = current.getParentId() == null
                    ? null
                    : portalRepository.selectById(current.getParentId());
        }
        return chain;
    }

    // ===== 以下为 JSON 反序列化helpers =====
    // 统一策略：解析失败记警告并按空值处理，不抛异常。
    // 理由是配置数据坏掉时，让页面少几个配色或文案仍然可用，好过整个门户 500 白屏；
    // 同时警告日志保留了「哪个门户的哪个字段坏了」的定位信息，运维能据此修数据。

    private Map<String, String> readMap(String json, String field, Long portalId) {
        if (StringUtils.isBlank(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, String> map = objectMapper.readValue(json, new TypeReference<Map<String, String>>() {
            });
            return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
        } catch (Exception e) {
            log.warn("门户 id={} 的 {} 解析失败，按空处理：{}", portalId, field, e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private List<String> readStringList(String json, String field, Long portalId) {
        if (StringUtils.isBlank(json)) {
            return List.of();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
            return list == null ? List.of() : list;
        } catch (Exception e) {
            log.warn("门户 id={} 的 {} 解析失败，按空列表处理：{}", portalId, field, e.getMessage());
            return List.of();
        }
    }

    private List<PortalConfigVO.QuickEntry> readQuickEntries(String json, Long portalId) {
        if (StringUtils.isBlank(json)) {
            return List.of();
        }
        try {
            List<PortalConfigVO.QuickEntry> list =
                    objectMapper.readValue(json, new TypeReference<List<PortalConfigVO.QuickEntry>>() {
                    });
            return list == null ? List.of() : list;
        } catch (Exception e) {
            log.warn("门户 id={} 的 {} 解析失败，按空列表处理：{}", portalId, F_QUICK_ENTRIES, e.getMessage());
            return List.of();
        }
    }

    private List<PortalConfigVO.LayoutBlock> readLayoutBlocks(String json, Long portalId) {
        if (StringUtils.isBlank(json)) {
            return List.of();
        }
        try {
            List<PortalConfigVO.LayoutBlock> blocks =
                    objectMapper.readValue(json, new TypeReference<List<PortalConfigVO.LayoutBlock>>() {
                    });
            if (blocks == null) {
                return List.of();
            }
            // 排序在服务端做：区块顺序是配置语义的一部分（order 升序），
            // 交给前端再排一次意味着同一份配置在不同实现下可能呈现不同次序
            blocks.sort(Comparator.comparingInt(
                    b -> b.getOrder() == null ? Integer.MAX_VALUE : b.getOrder()));
            return blocks;
        } catch (Exception e) {
            log.warn("门户 id={} 的 {} 解析失败，按空列表处理：{}", portalId, F_LAYOUT_BLOCKS, e.getMessage());
            return List.of();
        }
    }

    private Map<String, PortalConfigVO.StatusLabel> readStatusLabels(String json, String field, Long portalId) {
        if (StringUtils.isBlank(json)) {
            return new LinkedHashMap<>();
        }
        try {
            Map<String, PortalConfigVO.StatusLabel> map =
                    objectMapper.readValue(json, new TypeReference<Map<String, PortalConfigVO.StatusLabel>>() {
                    });
            return map == null ? new LinkedHashMap<>() : new LinkedHashMap<>(map);
        } catch (Exception e) {
            log.warn("门户 id={} 的 {} 解析失败，按空处理：{}", portalId, field, e.getMessage());
            return new LinkedHashMap<>();
        }
    }

    /** 字符串按「非空白」判空，其余非 null 即算有值 */
    private static boolean isFilled(Object value) {
        return value instanceof String s ? StringUtils.isNotBlank(s) : value != null;
    }
}
