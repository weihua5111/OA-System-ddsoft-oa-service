package org.flowengine.application.carousel.service;

import org.flowengine.application.carousel.dto.CarouselAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageAddDTO;
import org.flowengine.application.carousel.dto.CarouselImageUpdateDTO;
import org.flowengine.application.carousel.dto.CarouselImageVO;
import org.flowengine.application.carousel.dto.CarouselListVO;
import org.flowengine.application.carousel.dto.CarouselUpdateDTO;
import org.flowengine.application.carousel.dto.CarouselVO;
import org.flowengine.domain.model.carousel.entity.Carousel;
import org.flowengine.domain.model.carousel.entity.CarouselImage;
import org.flowengine.domain.model.carousel.repository.CarouselRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 轮播图应用服务行为锁定测试（重构前先写先绿，carousel 域首批测试）。
 *
 * <p>应用服务接到 Mockito 仓储桩上，锁定公共入口的<b>当前</b>行为：
 * 异常文案与抛出顺序（父记录存在性先于落库、图片存在性先于归属判定）、
 * 创建缺省值、patch 更新语义（null 不改）、排序下标写入与部分更新副作用、
 * VO 全字段映射。规则搬进实体后本文件一行不改，仍须全绿。
 *
 * <p>看似 bug 的存量语义一律锁住不修：add/addImage 用 DTO 值<b>无条件覆盖</b>
 * 工厂缺省（DTO 显式 null 会把 transitionSpeed=0.5、autoPlay=true、
 * sortOrder=0、showDescription=false、openMode=current 覆盖成 null）；
 * sortImages 中途抛异常时前面的图片已更新（无回滚桩，事务边界不在单测范围）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CarouselApplicationServiceBehaviorLockTest {

    private static final Long CAROUSEL_ID = 5L;
    private static final String USER = "u-1";

    @Mock
    private CarouselRepository repository;

    private CarouselApplicationService service() {
        return new CarouselApplicationService(repository);
    }

    private Carousel carousel(Long id) {
        Carousel c = new Carousel();
        c.setId(id);
        c.setName("旧名称");
        c.setStyleId(2);
        c.setGridColumns(3);
        c.setAutoPlay(false);
        c.setDisplayTime(5000);
        c.setTransitionSpeed(new BigDecimal("1.5"));
        c.setStatus(0);
        c.setSortOrder(7);
        c.setRemark("旧备注");
        c.setCreateBy("creator");
        c.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        c.setUpdateBy("updater");
        c.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        return c;
    }

    private CarouselImage image(Long id, Long carouselId) {
        CarouselImage img = new CarouselImage();
        img.setId(id);
        img.setCarouselId(carouselId);
        img.setImageUrl("old.png");
        img.setDescription("旧描述");
        img.setShowDescription(true);
        img.setLinkUrl("https://old");
        img.setOpenMode("new");
        img.setSortOrder(9);
        img.setStatus(0);
        img.setCreateBy("creator");
        img.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        img.setUpdateBy("updater");
        img.setUpdateTime(LocalDateTime.of(2026, 1, 2, 0, 0));
        return img;
    }

    // ==================== 列表查询 ====================

    @Test
    void 列表查询_名称与状态条件透传仓储() {
        when(repository.findListWithImageCount(any(Carousel.class))).thenReturn(List.of());
        service().findList("门户", 1);
        ArgumentCaptor<Carousel> captor = ArgumentCaptor.forClass(Carousel.class);
        verify(repository).findListWithImageCount(captor.capture());
        assertEquals("门户", captor.getValue().getName());
        assertEquals(1, captor.getValue().getStatus());
    }

    @Test
    void 列表查询_映射全字段含图片数量() {
        Carousel c = carousel(CAROUSEL_ID);
        c.setImageCount(4);
        when(repository.findListWithImageCount(any(Carousel.class))).thenReturn(List.of(c));
        List<CarouselListVO> vos = service().findList(null, null);
        assertEquals(1, vos.size());
        CarouselListVO vo = vos.get(0);
        assertEquals(CAROUSEL_ID, vo.getId());
        assertEquals("旧名称", vo.getName());
        assertEquals(2, vo.getStyleId());
        assertEquals(0, vo.getStatus());
        assertEquals(7, vo.getSortOrder());
        assertEquals(4, vo.getImageCount());
    }

    @Test
    void 列表查询_空结果返回空列表() {
        when(repository.findListWithImageCount(any(Carousel.class))).thenReturn(List.of());
        assertTrue(service().findList(null, null).isEmpty());
    }

    // ==================== 详情 ====================

    @Test
    void 详情_不存在返回null且不查图片() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.empty());
        assertNull(service().getDetail(CAROUSEL_ID));
        verify(repository, never()).findImagesByCarouselId(any());
    }

    @Test
    void 详情_映射全字段与图片列表() {
        Carousel c = carousel(CAROUSEL_ID);
        c.setImageCount(99);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(c));
        CarouselImage img = image(11L, CAROUSEL_ID);
        img.setRemark("图片备注");
        when(repository.findImagesByCarouselId(CAROUSEL_ID)).thenReturn(List.of(img));

        CarouselVO vo = service().getDetail(CAROUSEL_ID);
        assertEquals(CAROUSEL_ID, vo.getId());
        assertEquals("旧名称", vo.getName());
        assertEquals(2, vo.getStyleId());
        assertEquals(3, vo.getGridColumns());
        assertEquals(false, vo.getAutoPlay());
        assertEquals(5000, vo.getDisplayTime());
        assertEquals(new BigDecimal("1.5"), vo.getTransitionSpeed());
        assertEquals(0, vo.getStatus());
        assertEquals(7, vo.getSortOrder());
        assertEquals("旧备注", vo.getRemark());
        assertEquals("creator", vo.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), vo.getCreateTime());
        assertEquals("updater", vo.getUpdateBy());
        assertEquals(LocalDateTime.of(2026, 1, 2, 0, 0), vo.getUpdateTime());

        assertEquals(1, vo.getImages().size());
        CarouselImageVO iv = vo.getImages().get(0);
        assertEquals(11L, iv.getId());
        assertEquals(CAROUSEL_ID, iv.getCarouselId());
        assertEquals("old.png", iv.getImageUrl());
        assertEquals("旧描述", iv.getDescription());
        assertEquals(true, iv.getShowDescription());
        assertEquals("https://old", iv.getLinkUrl());
        assertEquals("new", iv.getOpenMode());
        assertEquals(9, iv.getSortOrder());
        assertEquals(0, iv.getStatus());
        assertEquals("creator", iv.getCreateBy());
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), iv.getCreateTime());
        assertEquals("updater", iv.getUpdateBy());
        assertEquals(LocalDateTime.of(2026, 1, 2, 0, 0), iv.getUpdateTime());
    }

    @Test
    void 详情_无图片时返回空图片列表() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        when(repository.findImagesByCarouselId(CAROUSEL_ID)).thenReturn(List.of());
        CarouselVO vo = service().getDetail(CAROUSEL_ID);
        assertNotNull(vo.getImages());
        assertTrue(vo.getImages().isEmpty());
    }

    // ==================== 新建轮播图 ====================

    private void stubSaveCarouselEcho(Long newId) {
        when(repository.save(any(Carousel.class))).thenAnswer(inv -> {
            Carousel c = inv.getArgument(0);
            c.setId(newId);
            return c;
        });
    }

    @Test
    void 新建_缺省启用零排序并记录创建人创建时间() {
        stubSaveCarouselEcho(100L);
        CarouselAddDTO dto = new CarouselAddDTO();
        dto.setName("门户轮播");
        dto.setStyleId(1);
        Long id = service().add(dto, USER);
        assertEquals(100L, id);
        ArgumentCaptor<Carousel> captor = ArgumentCaptor.forClass(Carousel.class);
        verify(repository).save(captor.capture());
        Carousel saved = captor.getValue();
        assertEquals("门户轮播", saved.getName());
        assertEquals(1, saved.getStyleId());
        assertEquals(1, saved.getStatus());
        assertEquals(0, saved.getSortOrder());
        assertEquals(USER, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
    }

    @Test
    void 新建_DTO缺省自动播放与显示时间落库() {
        stubSaveCarouselEcho(100L);
        CarouselAddDTO dto = new CarouselAddDTO();
        dto.setName("n");
        dto.setStyleId(3);
        service().add(dto, USER);
        ArgumentCaptor<Carousel> captor = ArgumentCaptor.forClass(Carousel.class);
        verify(repository).save(captor.capture());
        assertEquals(true, captor.getValue().getAutoPlay());
        assertEquals(3000, captor.getValue().getDisplayTime());
    }

    @Test
    void 新建_切换速度null覆盖工厂缺省值_存量语义() {
        stubSaveCarouselEcho(100L);
        CarouselAddDTO dto = new CarouselAddDTO();
        dto.setName("n");
        dto.setStyleId(1);
        // DTO 未设置 transitionSpeed（null），无条件覆盖工厂缺省 0.5
        service().add(dto, USER);
        ArgumentCaptor<Carousel> captor = ArgumentCaptor.forClass(Carousel.class);
        verify(repository).save(captor.capture());
        assertNull(captor.getValue().getTransitionSpeed());
    }

    @Test
    void 新建_显式null自动播放覆盖缺省true_存量语义() {
        stubSaveCarouselEcho(100L);
        CarouselAddDTO dto = new CarouselAddDTO();
        dto.setName("n");
        dto.setStyleId(1);
        dto.setAutoPlay(null);
        dto.setDisplayTime(null);
        service().add(dto, USER);
        ArgumentCaptor<Carousel> captor = ArgumentCaptor.forClass(Carousel.class);
        verify(repository).save(captor.capture());
        assertNull(captor.getValue().getAutoPlay());
        assertNull(captor.getValue().getDisplayTime());
    }

    @Test
    void 新建_全字段透传() {
        stubSaveCarouselEcho(100L);
        CarouselAddDTO dto = new CarouselAddDTO();
        dto.setName("全量");
        dto.setStyleId(4);
        dto.setGridColumns(2);
        dto.setAutoPlay(false);
        dto.setDisplayTime(8000);
        dto.setTransitionSpeed(new BigDecimal("2.0"));
        dto.setRemark("备注");
        service().add(dto, USER);
        ArgumentCaptor<Carousel> captor = ArgumentCaptor.forClass(Carousel.class);
        verify(repository).save(captor.capture());
        Carousel saved = captor.getValue();
        assertEquals(2, saved.getGridColumns());
        assertEquals(false, saved.getAutoPlay());
        assertEquals(8000, saved.getDisplayTime());
        assertEquals(new BigDecimal("2.0"), saved.getTransitionSpeed());
        assertEquals("备注", saved.getRemark());
    }

    // ==================== 更新轮播图 ====================

    private CarouselUpdateDTO updateDto(Long id) {
        CarouselUpdateDTO dto = new CarouselUpdateDTO();
        dto.setId(id);
        return dto;
    }

    @Test
    void 更新_不存在返回false且不更新() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.empty());
        assertFalse(service().update(updateDto(CAROUSEL_ID), USER));
        verify(repository, never()).update(any());
    }

    @Test
    void 更新_全null入参保留旧值_patch语义() {
        Carousel existing = carousel(CAROUSEL_ID);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(existing));
        assertTrue(service().update(updateDto(CAROUSEL_ID), USER));
        verify(repository).update(existing);
        assertEquals("旧名称", existing.getName());
        assertEquals(2, existing.getStyleId());
        assertEquals(3, existing.getGridColumns());
        assertEquals(false, existing.getAutoPlay());
        assertEquals(5000, existing.getDisplayTime());
        assertEquals(new BigDecimal("1.5"), existing.getTransitionSpeed());
        assertEquals(0, existing.getStatus());
        assertEquals("旧备注", existing.getRemark());
    }

    @Test
    void 更新_新值覆盖旧值() {
        Carousel existing = carousel(CAROUSEL_ID);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(existing));
        CarouselUpdateDTO dto = updateDto(CAROUSEL_ID);
        dto.setName("新名称");
        dto.setStyleId(1);
        dto.setGridColumns(6);
        dto.setAutoPlay(true);
        dto.setDisplayTime(1000);
        dto.setTransitionSpeed(new BigDecimal("0.8"));
        dto.setStatus(1);
        dto.setRemark("新备注");
        assertTrue(service().update(dto, USER));
        assertEquals("新名称", existing.getName());
        assertEquals(1, existing.getStyleId());
        assertEquals(6, existing.getGridColumns());
        assertEquals(true, existing.getAutoPlay());
        assertEquals(1000, existing.getDisplayTime());
        assertEquals(new BigDecimal("0.8"), existing.getTransitionSpeed());
        assertEquals(1, existing.getStatus());
        assertEquals("新备注", existing.getRemark());
    }

    @Test
    void 更新_状态null保留旧状态() {
        Carousel existing = carousel(CAROUSEL_ID);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(existing));
        CarouselUpdateDTO dto = updateDto(CAROUSEL_ID);
        dto.setName("只改名");
        service().update(dto, USER);
        assertEquals(0, existing.getStatus());
    }

    @Test
    void 更新_备注null保留旧备注() {
        Carousel existing = carousel(CAROUSEL_ID);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(existing));
        service().update(updateDto(CAROUSEL_ID), USER);
        assertEquals("旧备注", existing.getRemark());
    }

    @Test
    void 更新_备注空串覆盖_非null即生效() {
        Carousel existing = carousel(CAROUSEL_ID);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(existing));
        CarouselUpdateDTO dto = updateDto(CAROUSEL_ID);
        dto.setRemark("");
        service().update(dto, USER);
        assertEquals("", existing.getRemark());
    }

    @Test
    void 更新_记录更新人与更新时间() {
        Carousel existing = carousel(CAROUSEL_ID);
        LocalDateTime oldUpdateTime = existing.getUpdateTime();
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(existing));
        service().update(updateDto(CAROUSEL_ID), USER);
        assertEquals(USER, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertTrue(existing.getUpdateTime().isAfter(oldUpdateTime));
    }

    // ==================== 删除与状态 ====================

    @Test
    void 删除_透传仓储结果() {
        when(repository.deleteById(CAROUSEL_ID)).thenReturn(true);
        assertTrue(service().deleteById(CAROUSEL_ID));
        when(repository.deleteById(99L)).thenReturn(false);
        assertFalse(service().deleteById(99L));
    }

    @Test
    void 状态更新_影响行数大于零返回true() {
        when(repository.updateStatus(CAROUSEL_ID, 1)).thenReturn(1);
        assertTrue(service().updateStatus(CAROUSEL_ID, 1));
    }

    @Test
    void 状态更新_影响行数为零返回false() {
        when(repository.updateStatus(CAROUSEL_ID, 0)).thenReturn(0);
        assertFalse(service().updateStatus(CAROUSEL_ID, 0));
    }

    // ==================== 添加图片 ====================

    private CarouselImageAddDTO imageAddDto(Long carouselId) {
        CarouselImageAddDTO dto = new CarouselImageAddDTO();
        dto.setCarouselId(carouselId);
        dto.setImageUrl("a.png");
        return dto;
    }

    private void stubSaveImageEcho(Long newId) {
        when(repository.saveImage(any(CarouselImage.class))).thenAnswer(inv -> {
            CarouselImage img = inv.getArgument(0);
            img.setId(newId);
            return img;
        });
    }

    @Test
    void 添加图片_父轮播不存在抛异常且不落库_文案逐字() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.empty());
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().addImage(imageAddDto(CAROUSEL_ID), USER));
        assertEquals("轮播图不存在", ex.getMessage());
        verify(repository, never()).saveImage(any());
    }

    @Test
    void 添加图片_缺省启用并记录创建人创建时间() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        stubSaveImageEcho(200L);
        Long id = service().addImage(imageAddDto(CAROUSEL_ID), USER);
        assertEquals(200L, id);
        ArgumentCaptor<CarouselImage> captor = ArgumentCaptor.forClass(CarouselImage.class);
        verify(repository).saveImage(captor.capture());
        CarouselImage saved = captor.getValue();
        assertEquals(CAROUSEL_ID, saved.getCarouselId());
        assertEquals("a.png", saved.getImageUrl());
        assertEquals(1, saved.getStatus());
        assertEquals(USER, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
    }

    @Test
    void 添加图片_DTO缺省显示描述与打开方式落库() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        stubSaveImageEcho(200L);
        service().addImage(imageAddDto(CAROUSEL_ID), USER);
        ArgumentCaptor<CarouselImage> captor = ArgumentCaptor.forClass(CarouselImage.class);
        verify(repository).saveImage(captor.capture());
        assertEquals(false, captor.getValue().getShowDescription());
        assertEquals("current", captor.getValue().getOpenMode());
    }

    @Test
    void 添加图片_排序null覆盖缺省0_存量语义() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        stubSaveImageEcho(200L);
        // DTO 未设置 sortOrder（null），无条件覆盖工厂缺省 0
        service().addImage(imageAddDto(CAROUSEL_ID), USER);
        ArgumentCaptor<CarouselImage> captor = ArgumentCaptor.forClass(CarouselImage.class);
        verify(repository).saveImage(captor.capture());
        assertNull(captor.getValue().getSortOrder());
    }

    @Test
    void 添加图片_显式null显示描述与打开方式覆盖缺省_存量语义() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        stubSaveImageEcho(200L);
        CarouselImageAddDTO dto = imageAddDto(CAROUSEL_ID);
        dto.setShowDescription(null);
        dto.setOpenMode(null);
        service().addImage(dto, USER);
        ArgumentCaptor<CarouselImage> captor = ArgumentCaptor.forClass(CarouselImage.class);
        verify(repository).saveImage(captor.capture());
        assertNull(captor.getValue().getShowDescription());
        assertNull(captor.getValue().getOpenMode());
    }

    @Test
    void 添加图片_全字段透传() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        stubSaveImageEcho(200L);
        CarouselImageAddDTO dto = imageAddDto(CAROUSEL_ID);
        dto.setDescription("描述");
        dto.setShowDescription(true);
        dto.setLinkUrl("https://x");
        dto.setOpenMode("new");
        dto.setSortOrder(3);
        service().addImage(dto, USER);
        ArgumentCaptor<CarouselImage> captor = ArgumentCaptor.forClass(CarouselImage.class);
        verify(repository).saveImage(captor.capture());
        CarouselImage saved = captor.getValue();
        assertEquals("描述", saved.getDescription());
        assertEquals(true, saved.getShowDescription());
        assertEquals("https://x", saved.getLinkUrl());
        assertEquals("new", saved.getOpenMode());
        assertEquals(3, saved.getSortOrder());
    }

    // ==================== 更新图片 ====================

    private CarouselImageUpdateDTO imageUpdateDto(Long id) {
        CarouselImageUpdateDTO dto = new CarouselImageUpdateDTO();
        dto.setId(id);
        return dto;
    }

    @Test
    void 更新图片_不存在返回false且不更新() {
        when(repository.findImageById(11L)).thenReturn(Optional.empty());
        assertFalse(service().updateImage(imageUpdateDto(11L), USER));
        verify(repository, never()).updateImage(any());
    }

    @Test
    void 更新图片_全null入参保留旧值_patch语义() {
        CarouselImage existing = image(11L, CAROUSEL_ID);
        when(repository.findImageById(11L)).thenReturn(Optional.of(existing));
        assertTrue(service().updateImage(imageUpdateDto(11L), USER));
        verify(repository).updateImage(existing);
        assertEquals("old.png", existing.getImageUrl());
        assertEquals("旧描述", existing.getDescription());
        assertEquals(true, existing.getShowDescription());
        assertEquals("https://old", existing.getLinkUrl());
        assertEquals("new", existing.getOpenMode());
        assertEquals(9, existing.getSortOrder());
        assertEquals(0, existing.getStatus());
    }

    @Test
    void 更新图片_新值覆盖旧值() {
        CarouselImage existing = image(11L, CAROUSEL_ID);
        when(repository.findImageById(11L)).thenReturn(Optional.of(existing));
        CarouselImageUpdateDTO dto = imageUpdateDto(11L);
        dto.setImageUrl("new.png");
        dto.setDescription("新描述");
        dto.setShowDescription(false);
        dto.setLinkUrl("https://new");
        dto.setOpenMode("current");
        dto.setSortOrder(1);
        dto.setStatus(1);
        assertTrue(service().updateImage(dto, USER));
        assertEquals("new.png", existing.getImageUrl());
        assertEquals("新描述", existing.getDescription());
        assertEquals(false, existing.getShowDescription());
        assertEquals("https://new", existing.getLinkUrl());
        assertEquals("current", existing.getOpenMode());
        assertEquals(1, existing.getSortOrder());
        assertEquals(1, existing.getStatus());
    }

    @Test
    void 更新图片_排序与状态null保留旧值() {
        CarouselImage existing = image(11L, CAROUSEL_ID);
        when(repository.findImageById(11L)).thenReturn(Optional.of(existing));
        CarouselImageUpdateDTO dto = imageUpdateDto(11L);
        dto.setImageUrl("only-url.png");
        service().updateImage(dto, USER);
        assertEquals(9, existing.getSortOrder());
        assertEquals(0, existing.getStatus());
    }

    @Test
    void 更新图片_记录更新人与更新时间() {
        CarouselImage existing = image(11L, CAROUSEL_ID);
        LocalDateTime oldUpdateTime = existing.getUpdateTime();
        when(repository.findImageById(11L)).thenReturn(Optional.of(existing));
        service().updateImage(imageUpdateDto(11L), USER);
        assertEquals(USER, existing.getUpdateBy());
        assertNotNull(existing.getUpdateTime());
        assertTrue(existing.getUpdateTime().isAfter(oldUpdateTime));
    }

    // ==================== 删除图片 ====================

    @Test
    void 删除图片_透传仓储结果() {
        when(repository.deleteImageById(11L)).thenReturn(true);
        assertTrue(service().deleteImage(11L));
        when(repository.deleteImageById(99L)).thenReturn(false);
        assertFalse(service().deleteImage(99L));
    }

    // ==================== 图片排序 ====================

    @Test
    void 排序_轮播不存在返回false() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.empty());
        assertFalse(service().sortImages(CAROUSEL_ID, List.of(11L)));
        verifyNoInteractionsOnImages();
    }

    private void verifyNoInteractionsOnImages() {
        verify(repository, never()).findImageById(any());
        verify(repository, never()).updateImage(any());
    }

    @Test
    void 排序_空列表直接返回true() {
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        assertTrue(service().sortImages(CAROUSEL_ID, List.of()));
        verifyNoInteractionsOnImages();
    }

    @Test
    void 排序_按位置写下标并刷新更新时间() {
        CarouselImage first = image(11L, CAROUSEL_ID);
        CarouselImage second = image(12L, CAROUSEL_ID);
        LocalDateTime oldFirst = first.getUpdateTime();
        LocalDateTime oldSecond = second.getUpdateTime();
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        when(repository.findImageById(11L)).thenReturn(Optional.of(first));
        when(repository.findImageById(12L)).thenReturn(Optional.of(second));

        assertTrue(service().sortImages(CAROUSEL_ID, List.of(12L, 11L)));

        // 下标按请求列表位置：12 排 0，11 排 1（不是按原 sortOrder）
        assertEquals(0, second.getSortOrder());
        assertEquals(1, first.getSortOrder());
        assertTrue(first.getUpdateTime().isAfter(oldFirst));
        assertTrue(second.getUpdateTime().isAfter(oldSecond));
        InOrder order = inOrder(repository);
        order.verify(repository).updateImage(second);
        order.verify(repository).updateImage(first);
    }

    @Test
    void 排序_图片不存在抛异常且先前图片已更新_文案逐字() {
        CarouselImage first = image(11L, CAROUSEL_ID);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        when(repository.findImageById(11L)).thenReturn(Optional.of(first));
        when(repository.findImageById(12L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().sortImages(CAROUSEL_ID, List.of(11L, 12L)));
        assertEquals("图片不存在: 12", ex.getMessage());
        // 存在性先于归属：第一张已按下标 0 更新（部分更新副作用锁住）
        assertEquals(0, first.getSortOrder());
        verify(repository).updateImage(first);
    }

    @Test
    void 排序_图片不属于当前轮播抛异常_文案逐字() {
        CarouselImage alien = image(12L, 99L);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        when(repository.findImageById(12L)).thenReturn(Optional.of(alien));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().sortImages(CAROUSEL_ID, List.of(12L)));
        assertEquals("图片不属于当前轮播图: 12", ex.getMessage());
        verify(repository, never()).updateImage(any());
        assertEquals(9, alien.getSortOrder());
    }

    @Test
    void 排序_越权图片被拒且先前图片已更新() {
        CarouselImage first = image(11L, CAROUSEL_ID);
        CarouselImage alien = image(12L, 99L);
        when(repository.findById(CAROUSEL_ID)).thenReturn(Optional.of(carousel(CAROUSEL_ID)));
        when(repository.findImageById(11L)).thenReturn(Optional.of(first));
        when(repository.findImageById(12L)).thenReturn(Optional.of(alien));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service().sortImages(CAROUSEL_ID, List.of(11L, 12L)));
        assertEquals("图片不属于当前轮播图: 12", ex.getMessage());
        assertEquals(0, first.getSortOrder());
        verify(repository).updateImage(first);
        verify(repository, never()).updateImage(alien);
    }
}