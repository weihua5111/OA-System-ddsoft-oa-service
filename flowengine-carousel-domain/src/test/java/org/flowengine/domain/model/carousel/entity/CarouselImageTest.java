package org.flowengine.domain.model.carousel.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 轮播图图片实体规则单元测试（carousel domain 首批测试）。
 *
 * <p>锁定工厂缺省、创建期初始化的无条件覆盖口径（null 同样覆盖，存量语义）、
 * 编辑覆盖的 patch 语义（判定针对入参新值而非 this 旧值）、排序落位、
 * 归属守卫的异常文案与 null 语义。
 */
@Tag("dev")
@Tag("local")
class CarouselImageTest {

    private CarouselImage existing() {
        CarouselImage img = new CarouselImage();
        img.setId(11L);
        img.setCarouselId(5L);
        img.setImageUrl("old.png");
        img.setDescription("旧描述");
        img.setShowDescription(true);
        img.setLinkUrl("https://old");
        img.setOpenMode("new");
        img.setSortOrder(9);
        img.setStatus(0);
        img.setUpdateBy("old-updater");
        img.setUpdateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        return img;
    }

    // ==================== 工厂缺省 ====================

    @Test
    void 工厂创建_缺省启用零排序不显描述当前窗口() {
        CarouselImage img = CarouselImage.create(5L, "a.png");
        assertEquals(1, img.getStatus());
        assertEquals(0, img.getSortOrder());
        assertEquals(false, img.getShowDescription());
        assertEquals("current", img.getOpenMode());
    }

    @Test
    void 工厂创建_归属与URL落值其余字段为空() {
        CarouselImage img = CarouselImage.create(5L, "a.png");
        assertEquals(5L, img.getCarouselId());
        assertEquals("a.png", img.getImageUrl());
        assertNull(img.getId());
        assertNull(img.getDescription());
        assertNull(img.getLinkUrl());
        assertNull(img.getCreateBy());
        assertNull(img.getCreateTime());
    }

    // ==================== 创建期初始化 ====================

    @Test
    void 创建初始化_全量配置透传并记录创建人创建时间() {
        CarouselImage img = CarouselImage.create(5L, "a.png");
        img.initForCreate("描述", true, "https://x", "new", 3, "u-1");
        assertEquals("描述", img.getDescription());
        assertEquals(true, img.getShowDescription());
        assertEquals("https://x", img.getLinkUrl());
        assertEquals("new", img.getOpenMode());
        assertEquals(3, img.getSortOrder());
        assertEquals("u-1", img.getCreateBy());
        assertNotNull(img.getCreateTime());
    }

    @Test
    void 创建初始化_null无条件覆盖工厂缺省_存量语义() {
        CarouselImage img = CarouselImage.create(5L, "a.png");
        img.initForCreate(null, null, null, null, null, "u-1");
        assertNull(img.getShowDescription());
        assertNull(img.getOpenMode());
        assertNull(img.getSortOrder());
        assertNull(img.getDescription());
        assertNull(img.getLinkUrl());
    }

    @Test
    void 创建初始化_不触碰状态() {
        CarouselImage img = CarouselImage.create(5L, "a.png");
        img.initForCreate("d", true, "l", "new", 2, "u-1");
        assertEquals(1, img.getStatus());
    }

    // ==================== 编辑覆盖 ====================

    @Test
    void 编辑覆盖_全null入参保留全部旧值() {
        CarouselImage img = existing();
        img.applyUpdate(null, null, null, null, null, null, null, "u-2");
        assertEquals("old.png", img.getImageUrl());
        assertEquals("旧描述", img.getDescription());
        assertEquals(true, img.getShowDescription());
        assertEquals("https://old", img.getLinkUrl());
        assertEquals("new", img.getOpenMode());
        assertEquals(9, img.getSortOrder());
        assertEquals(0, img.getStatus());
        assertEquals(5L, img.getCarouselId());
    }

    @Test
    void 编辑覆盖_新值覆盖旧值() {
        CarouselImage img = existing();
        img.applyUpdate("new.png", "新描述", false, "https://new", "current", 1, 1, "u-2");
        assertEquals("new.png", img.getImageUrl());
        assertEquals("新描述", img.getDescription());
        assertEquals(false, img.getShowDescription());
        assertEquals("https://new", img.getLinkUrl());
        assertEquals("current", img.getOpenMode());
        assertEquals(1, img.getSortOrder());
        assertEquals(1, img.getStatus());
    }

    @Test
    void 编辑覆盖_排序null保留零生效() {
        CarouselImage img = existing();
        img.applyUpdate(null, null, null, null, null, null, null, "u-2");
        assertEquals(9, img.getSortOrder());
        img.applyUpdate(null, null, null, null, null, 0, null, "u-2");
        assertEquals(0, img.getSortOrder());
    }

    @Test
    void 编辑覆盖_状态null保留旧值() {
        CarouselImage img = existing();
        img.applyUpdate("only-url.png", null, null, null, null, null, null, "u-2");
        assertEquals(0, img.getStatus());
        assertEquals("only-url.png", img.getImageUrl());
    }

    @Test
    void 编辑覆盖_记录更新人与更新时间() {
        CarouselImage img = existing();
        LocalDateTime old = img.getUpdateTime();
        img.applyUpdate(null, null, null, null, null, null, null, "u-2");
        assertEquals("u-2", img.getUpdateBy());
        assertNotNull(img.getUpdateTime());
        assertTrue(img.getUpdateTime().isAfter(old));
    }

    // ==================== 排序落位 ====================

    @Test
    void 排序落位_写排序并刷新更新时间() {
        CarouselImage img = existing();
        LocalDateTime old = img.getUpdateTime();
        img.applySortOrder(0);
        assertEquals(0, img.getSortOrder());
        assertNotNull(img.getUpdateTime());
        assertTrue(img.getUpdateTime().isAfter(old));
    }

    @Test
    void 排序落位_null也写入_无守卫() {
        CarouselImage img = existing();
        img.applySortOrder(null);
        assertNull(img.getSortOrder());
    }

    // ==================== 归属守卫 ====================

    @Test
    void 归属守卫_同归属通过() {
        CarouselImage img = existing();
        assertDoesNotThrow(() -> img.requireBelongsTo(5L));
        assertEquals(9, img.getSortOrder());
    }

    @Test
    void 归属守卫_异归属拒绝_文案逐字() {
        CarouselImage img = existing();
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> img.requireBelongsTo(99L));
        assertEquals("图片不属于当前轮播图: 11", ex.getMessage());
    }

    @Test
    void 归属守卫_图片归属为空拒绝() {
        CarouselImage img = existing();
        img.setCarouselId(null);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> img.requireBelongsTo(5L));
        assertEquals("图片不属于当前轮播图: 11", ex.getMessage());
    }

    @Test
    void 归属守卫_入参null抛NPE_存量语义() {
        CarouselImage img = existing();
        assertThrows(NullPointerException.class, () -> img.requireBelongsTo(null));
    }

    // ==================== 既有方法锁底 ====================

    @Test
    void 图片信息更新_逐字段独立patch() {
        CarouselImage img = existing();
        img.updateInfo(null, "只改描述", null, null, null);
        assertEquals("只改描述", img.getDescription());
        assertEquals("old.png", img.getImageUrl());
        assertEquals(true, img.getShowDescription());
        assertEquals("https://old", img.getLinkUrl());
        assertEquals("new", img.getOpenMode());
    }

    @Test
    void 排序更新_null也覆盖_无守卫() {
        CarouselImage img = existing();
        img.updateSortOrder(null);
        assertNull(img.getSortOrder());
    }

    @Test
    void 状态更新_null也覆盖_无守卫() {
        CarouselImage img = existing();
        img.updateStatus(null);
        assertNull(img.getStatus());
    }

    @Test
    void 标记删除_删除标志置1() {
        CarouselImage img = existing();
        img.markDeleted();
        assertEquals("1", img.getDelFlag());
    }
}