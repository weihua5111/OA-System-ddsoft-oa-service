package org.flowengine.domain.model.carousel.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 轮播图实体规则单元测试（carousel domain 首批测试）。
 *
 * <p>锁定工厂缺省、创建期初始化的无条件覆盖口径（null 同样覆盖，存量语义）、
 * 编辑覆盖的 patch 语义（判定针对入参新值而非 this 旧值）、状态与备注守卫。
 */
@Tag("dev")
@Tag("local")
class CarouselTest {

    private Carousel existing() {
        Carousel c = new Carousel();
        c.setId(5L);
        c.setName("旧名称");
        c.setStyleId(2);
        c.setGridColumns(3);
        c.setAutoPlay(false);
        c.setDisplayTime(5000);
        c.setTransitionSpeed(new BigDecimal("1.5"));
        c.setStatus(0);
        c.setSortOrder(7);
        c.setRemark("旧备注");
        c.setUpdateBy("old-updater");
        c.setUpdateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        return c;
    }

    // ==================== 工厂缺省 ====================

    @Test
    void 工厂创建_缺省启用零排序自动播放三千毫秒速度零点五() {
        Carousel c = Carousel.create("门户", 1);
        assertEquals(1, c.getStatus());
        assertEquals(0, c.getSortOrder());
        assertEquals(true, c.getAutoPlay());
        assertEquals(3000, c.getDisplayTime());
        assertEquals(BigDecimal.valueOf(0.5), c.getTransitionSpeed());
    }

    @Test
    void 工厂创建_名称样式落值其余字段为空() {
        Carousel c = Carousel.create("门户", 4);
        assertEquals("门户", c.getName());
        assertEquals(4, c.getStyleId());
        assertNull(c.getId());
        assertNull(c.getGridColumns());
        assertNull(c.getRemark());
        assertNull(c.getCreateBy());
        assertNull(c.getCreateTime());
        assertNull(c.getDelFlag());
    }

    // ==================== 创建期初始化 ====================

    @Test
    void 创建初始化_全量配置透传并记录创建人创建时间() {
        Carousel c = Carousel.create("n", 1);
        c.initForCreate(2, false, 8000, new BigDecimal("2.0"), "备注", "u-1");
        assertEquals(2, c.getGridColumns());
        assertEquals(false, c.getAutoPlay());
        assertEquals(8000, c.getDisplayTime());
        assertEquals(new BigDecimal("2.0"), c.getTransitionSpeed());
        assertEquals("备注", c.getRemark());
        assertEquals("u-1", c.getCreateBy());
        assertNotNull(c.getCreateTime());
    }

    @Test
    void 创建初始化_null无条件覆盖工厂缺省_存量语义() {
        Carousel c = Carousel.create("n", 1);
        c.initForCreate(null, null, null, null, null, "u-1");
        assertNull(c.getAutoPlay());
        assertNull(c.getDisplayTime());
        assertNull(c.getTransitionSpeed());
        assertNull(c.getGridColumns());
        assertNull(c.getRemark());
    }

    @Test
    void 创建初始化_不触碰状态与排序() {
        Carousel c = Carousel.create("n", 1);
        c.initForCreate(2, true, 1000, BigDecimal.ONE, "r", "u-1");
        assertEquals(1, c.getStatus());
        assertEquals(0, c.getSortOrder());
    }

    // ==================== 编辑覆盖 ====================

    @Test
    void 编辑覆盖_全null入参保留全部旧值() {
        Carousel c = existing();
        c.applyUpdate(null, null, null, null, null, null, null, null, "u-2");
        assertEquals("旧名称", c.getName());
        assertEquals(2, c.getStyleId());
        assertEquals(3, c.getGridColumns());
        assertEquals(false, c.getAutoPlay());
        assertEquals(5000, c.getDisplayTime());
        assertEquals(new BigDecimal("1.5"), c.getTransitionSpeed());
        assertEquals(0, c.getStatus());
        assertEquals("旧备注", c.getRemark());
        assertEquals(7, c.getSortOrder());
    }

    @Test
    void 编辑覆盖_新值覆盖旧值() {
        Carousel c = existing();
        c.applyUpdate("新名称", 1, 6, true, 1000, new BigDecimal("0.8"), 1, "新备注", "u-2");
        assertEquals("新名称", c.getName());
        assertEquals(1, c.getStyleId());
        assertEquals(6, c.getGridColumns());
        assertEquals(true, c.getAutoPlay());
        assertEquals(1000, c.getDisplayTime());
        assertEquals(new BigDecimal("0.8"), c.getTransitionSpeed());
        assertEquals(1, c.getStatus());
        assertEquals("新备注", c.getRemark());
    }

    @Test
    void 编辑覆盖_逐字段独立patch只改名其余保留() {
        Carousel c = existing();
        c.applyUpdate("只改名", null, null, null, null, null, null, null, "u-2");
        assertEquals("只改名", c.getName());
        assertEquals(2, c.getStyleId());
        assertEquals(3, c.getGridColumns());
        assertEquals(false, c.getAutoPlay());
        assertEquals(5000, c.getDisplayTime());
        assertEquals(new BigDecimal("1.5"), c.getTransitionSpeed());
    }

    @Test
    void 编辑覆盖_状态null保留旧状态非null生效() {
        Carousel c = existing();
        c.applyUpdate(null, null, null, null, null, null, null, null, "u-2");
        assertEquals(0, c.getStatus());
        c.applyUpdate(null, null, null, null, null, null, 1, null, "u-2");
        assertEquals(1, c.getStatus());
    }

    @Test
    void 编辑覆盖_备注null保留空串覆盖() {
        Carousel c = existing();
        c.applyUpdate(null, null, null, null, null, null, null, null, "u-2");
        assertEquals("旧备注", c.getRemark());
        c.applyUpdate(null, null, null, null, null, null, null, "", "u-2");
        assertEquals("", c.getRemark());
    }

    @Test
    void 编辑覆盖_记录更新人与更新时间() {
        Carousel c = existing();
        LocalDateTime old = c.getUpdateTime();
        c.applyUpdate(null, null, null, null, null, null, null, null, "u-2");
        assertEquals("u-2", c.getUpdateBy());
        assertNotNull(c.getUpdateTime());
        assertTrue(c.getUpdateTime().isAfter(old));
    }

    @Test
    void 编辑覆盖_更新人null同样覆盖_存量语义() {
        Carousel c = existing();
        c.applyUpdate(null, null, null, null, null, null, null, null, null);
        assertNull(c.getUpdateBy());
    }

    // ==================== 既有方法锁底 ====================

    @Test
    void 基本信息更新_逐字段独立patch() {
        Carousel c = existing();
        c.updateBasicInfo(null, 9, null, null, null, null);
        assertEquals(9, c.getStyleId());
        assertEquals("旧名称", c.getName());
        assertEquals(3, c.getGridColumns());
        assertEquals(false, c.getAutoPlay());
        assertEquals(5000, c.getDisplayTime());
        assertEquals(new BigDecimal("1.5"), c.getTransitionSpeed());
    }

    @Test
    void 状态更新_null也覆盖_无守卫() {
        Carousel c = existing();
        c.updateStatus(null);
        assertNull(c.getStatus());
    }

    @Test
    void 标记删除_删除标志置1() {
        Carousel c = existing();
        c.markDeleted();
        assertEquals("1", c.getDelFlag());
    }
}