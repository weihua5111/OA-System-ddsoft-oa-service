package org.flowengine.reservation.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.reservation.api.vo.PortalConfigVO;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPortal;
import org.flowengine.reservation.domain.repository.FeRsvPortalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 门户级联合并测试。
 * 20261007-chenweihua：级联是白标能力最容易写错的地方——
 * 逐字段回退与整块覆盖的边界、父级覆盖子级的方向、环的处理，
 * 每一个写错都表现为「某个门户配色对、某个门户字体不对」，人工点页面很难稳定复现。
 */
@Tag("dev")
@DisplayName("门户配置级联合并")
class PortalConfigAssemblerTest {

    private PortalConfigAssembler assembler;
    private Map<Long, FeRsvPortal> store;

    /** 主键 -> 门户，替身仓储只服务本测试，不引入 mock 框架 */
    private class StubRepository implements FeRsvPortalRepository {
        @Override
        public FeRsvPortal selectByPortalKey(String portalKey) {
            return store.values().stream()
                    .filter(p -> p.getPortalKey().equals(portalKey))
                    .findFirst().orElse(null);
        }

        @Override
        public FeRsvPortal selectById(Long id) {
            return store.get(id);
        }

        @Override
        public java.util.List<FeRsvPortal> listByBizForm(String bizForm) {
            return store.values().stream()
                    .filter(p -> bizForm == null || bizForm.equals(p.getBizForm()))
                    .toList();
        }

        @Override
        public PageResult<FeRsvPortal> selectPage(
                int pageNum, int pageSize,
                String bizForm, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public int insert(FeRsvPortal portal) {
            store.put(portal.getId(), portal);
            return 1;
        }

        @Override
        public int update(FeRsvPortal portal) {
            store.put(portal.getId(), portal);
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            store.remove(id);
            return 1;
        }

        @Override
        public boolean existsByPortalKey(String portalKey, Long excludePortalId) {
            return store.values().stream().anyMatch(p -> p.getPortalKey().equals(portalKey)
                    && !p.getId().equals(excludePortalId));
        }

        @Override
        public boolean existsChild(Long parentId) {
            return store.values().stream().anyMatch(p -> parentId.equals(p.getParentId()));
        }
    }

    @BeforeEach
    void setUp() {
        store = new HashMap<>();
        assembler = new PortalConfigAssembler(new StubRepository(), new ObjectMapper());
    }

    @Test
    @DisplayName("子门户只配 Logo 与主色时，字体圆角应从父级继承")
    void childInheritsScalarFieldsFromParent() {
        FeRsvPortal parent = portal(1L, "default", null);
        parent.setFontFamily("Source Han Sans")
                .setRadiusStyle("flat")
                .setDensity("loose")
                .setBrandColor("#111111")
                .setFaviconUrl("/favicon-default.ico");
        FeRsvPortal child = portal(2L, "child", 1L);
        // 子门户只配 Logo 与主色
        child.setLogoUrl("/logo-child.png")
                .setBrandColor("#0EA5E9");

        PortalConfigVO vo = assembler.assemble(child);

        // 本级配的用本级
        assertEquals("#0EA5E9", vo.getBrandColor());
        assertEquals("/logo-child.png", vo.getLogoUrl());
        // 本级没配的回落到父级
        assertEquals("Source Han Sans", vo.getFontFamily());
        assertEquals("flat", vo.getRadiusStyle());
        assertEquals("loose", vo.getDensity());
        assertEquals("/favicon-default.ico", vo.getFaviconUrl());
    }

    @Test
    @DisplayName("siteName 未配时回落到门户管理名")
    void siteNameFallsBackToPortalName() {
        FeRsvPortal portal = portal(1L, "default", null);
        portal.setName("预约门户");
        PortalConfigVO vo = assembler.assemble(portal);
        assertEquals("预约门户", vo.getSiteName());
    }

    @Test
    @DisplayName("轮播图整体替换而非与父级合并")
    void bannerUrlsReplacedNotMerged() {
        FeRsvPortal parent = portal(1L, "default", null);
        parent.setBannerUrls("[\"/a.png\",\"/b.png\",\"/c.png\"]");
        FeRsvPortal child = portal(2L, "child", 1L);
        child.setBannerUrls("[\"/x.png\"]");

        PortalConfigVO vo = assembler.assemble(child);

        // 子门户配了一张就只应看到一张；看到父级的图会让用户以为自己的配置没生效
        assertEquals(1, vo.getBannerUrls().size());
        assertEquals("/x.png", vo.getBannerUrls().get(0));
    }

    @Test
    @DisplayName("文案表按键合并，子门户改一个词不影响父级其他词")
    void labelsMergedByKey() {
        FeRsvPortal parent = portal(1L, "default", null);
        parent.setNavLabels("{\"home\":\"首页\",\"myOrder\":\"我的预约\",\"catalog\":\"服务列表\"}");
        FeRsvPortal child = portal(2L, "child", 1L);
        child.setNavLabels("{\"myOrder\":\"我的会议\"}");

        PortalConfigVO vo = assembler.assemble(child);

        assertEquals("我的会议", vo.getNavLabels().get("myOrder"));
        assertEquals("首页", vo.getNavLabels().get("home"));
        assertEquals("服务列表", vo.getNavLabels().get("catalog"));
        assertEquals(3, vo.getNavLabels().size());
    }

    @Test
    @DisplayName("三级级联：祖父的值在本级与父级都没配时生效")
    void threeLevelCascade() {
        FeRsvPortal grand = portal(1L, "default", null);
        grand.setFontFamily("GrandFont");
        FeRsvPortal parent = portal(2L, "parent", 1L);
        parent.setLogoUrl("/parent.png");
        FeRsvPortal child = portal(3L, "child", 2L);
        child.setBrandColor("#ABCDEF");

        PortalConfigVO vo = assembler.assemble(child);

        assertEquals("#ABCDEF", vo.getBrandColor());
        assertEquals("/parent.png", vo.getLogoUrl());
        assertEquals("GrandFont", vo.getFontFamily());
    }

    @Test
    @DisplayName("parentId 配成自身形成环时截断而非死循环")
    void selfCycleTruncated() {
        FeRsvPortal portal = portal(1L, "self", 1L);
        portal.setFontFamily("SelfFont");

        // 配成环不该让调用方崩掉：截断后仍应返回已合并出的结果
        PortalConfigVO vo = assembler.assemble(portal);

        assertNotNull(vo);
        assertEquals("SelfFont", vo.getFontFamily());
    }

    @Test
    @DisplayName("parentId 指向已不存在的父级时按本级取值")
    void danglingParentIgnored() {
        FeRsvPortal child = portal(2L, "child", 999L);
        child.setBrandColor("#123456");

        PortalConfigVO vo = assembler.assemble(child);

        assertEquals("#123456", vo.getBrandColor());
    }

    @Test
    @DisplayName("jsonb 内容损坏时按空处理而非抛异常")
    void brokenJsonDegradedGracefully() {
        FeRsvPortal portal = portal(1L, "default", null);
        portal.setBrandColor("#0EA5E9");
        // 模拟管理员在库里存了坏 JSON
        portal.setColorTokens("{这不是合法JSON");
        portal.setLayoutBlocks("]]]");

        PortalConfigVO vo = assembler.assemble(portal);

        // 页面少了配色和区块仍可用，比整个门户 500 白屏好
        assertEquals("#0EA5E9", vo.getBrandColor());
        assertTrue(vo.getColorTokens().isEmpty());
        assertTrue(vo.getLayoutBlocks().isEmpty());
    }

    @Test
    @DisplayName("首页区块按 order 升序排列，order 为空的排最后")
    void layoutBlocksSortedByOrder() {
        FeRsvPortal portal = portal(1L, "default", null);
        portal.setLayoutBlocks("""
                [
                  {"type":"myOrders","enabled":true,"order":3},
                  {"type":"hero","enabled":true,"order":1},
                  {"type":"serviceCatalog","enabled":true,"order":2}
                ]
                """);

        PortalConfigVO vo = assembler.assemble(portal);

        assertEquals(3, vo.getLayoutBlocks().size());
        assertEquals("hero", vo.getLayoutBlocks().get(0).getType());
        assertEquals("serviceCatalog", vo.getLayoutBlocks().get(1).getType());
        assertEquals("myOrders", vo.getLayoutBlocks().get(2).getType());
    }

    @Test
    @DisplayName("按 portalKey 组装：门户不存在返回 null 交调用方决策")
    void assembleByKeyReturnsNullWhenAbsent() {
        assertNull(assembler.assembleByKey("not-exist"));
    }

    @Test
    @DisplayName("按 portalKey 组装：命中则返回合并结果")
    void assembleByKeyReturnsMergedConfig() {
        FeRsvPortal portal = portal(1L, "onsite", null);
        portal.setBrandColor("#059669");

        PortalConfigVO vo = assembler.assembleByKey("onsite");

        assertNotNull(vo);
        assertEquals("onsite", vo.getPortalKey());
        assertEquals("#059669", vo.getBrandColor());
    }

    /**
     * 构造门户并自动登记进仓储替身。
     * 自动登记是有意的：级联测试要构造「本级 + 父级 + 祖父级」的对象图，
     * 若忘记把父级登记进去，selectById 返回 null，链只剩本级，
     * 表现为「父级继承断言失败」——一个看起来像实现有 bug、实则是用例自身没搭好场景的坑。
     */
    private FeRsvPortal portal(Long id, String portalKey, Long parentId) {
        FeRsvPortal portal = new FeRsvPortal()
                .setId(id)
                .setCode("CODE_" + portalKey)
                .setName("门户" + portalKey)
                .setPortalKey(portalKey)
                .setBizForm("booking")
                .setParentId(parentId)
                .setDelFlag("0")
                .setStatus("0");
        store.put(id, portal);
        return portal;
    }
}
