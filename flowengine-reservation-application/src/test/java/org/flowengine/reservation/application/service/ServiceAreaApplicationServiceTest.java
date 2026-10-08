package org.flowengine.reservation.application.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.domain.entity.FeRsvAsset;
import org.flowengine.reservation.domain.entity.FeRsvServiceArea;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.reservation.domain.repository.FeRsvAssetRepository;
import org.flowengine.reservation.domain.repository.FeRsvServiceAreaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 服务范围地理围栏与资产测试。
 * 20261007-chenweihua：距离算法按纬度做东西向修正，
 * 不修正会让高纬度地区距离偏大近一倍、围栏整体外扩，而现象只是「边界不准」。
 */
@Tag("dev")
@DisplayName("服务范围围栏与资产")
class ServiceAreaApplicationServiceTest {

    private ServiceAreaApplicationService areaService;
    private List<FeRsvServiceArea> areas;
    private StubAssetRepository assetRepository;

    @BeforeEach
    void setUp() {
        areas = new ArrayList<>();
        areaService = new ServiceAreaApplicationService(new StubAreaRepository());
        assetRepository = new StubAssetRepository();
    }

    // ===== 半径判定 =====

    @Test
    @DisplayName("圆心附近的点在半径内")
    void pointNearCenterInRadius() {
        FeRsvServiceArea area = radiusArea("城区", "113.2644000", "23.1291000", 5);
        areas.add(area);
        // 约 1.1 公里（在 5 公里内）
        assertTrue(areaService.inAnyArea(new BigDecimal("113.2800000"), new BigDecimal("23.1291000")));
    }

    @Test
    @DisplayName("超出半径的点判界外")
    void pointBeyondRadius() {
        FeRsvServiceArea area = radiusArea("城区", "113.2644000", "23.1291000", 5);
        areas.add(area);
        // 约 55 公里，远超 5 公里
        assertFalse(areaService.inAnyArea(new BigDecimal("114.3000000"), new BigDecimal("23.1291000")));
    }

    @Test
    @DisplayName("恰好在边界上算命中")
    void pointOnBoundaryInRadius() {
        FeRsvServiceArea area = radiusArea("城区", "113.2644000", "23.1291000", 10);
        areas.add(area);
        // 用同一经度、南北各约 10 公里，边界含等号
        assertTrue(areaService.inAnyArea(new BigDecimal("113.2644000"), new BigDecimal("23.2192000")));
    }

    @Test
    @DisplayName("高纬度地区距离按 cos 修正，不外扩一倍")
    void highLatitudeDistanceCorrected() {
        // 哈尔滨（北纬 45.8°）东西向 1 度经度实际只有约 78 公里，
        // 不除以 cos(纬度) 会算成 111 公里，围栏整体外扩近一倍
        BigDecimal distance = areaService.distanceKm(
                new BigDecimal("126.5346000"), new BigDecimal("45.8038000"),
                new BigDecimal("127.5346000"), new BigDecimal("45.8038000"));
        assertNotNull(distance);
        // 应在 70~85 公里之间（真值约 78.4 公里）；不修正会是 111 公里
        assertTrue(distance.compareTo(new BigDecimal("70")) > 0
                && distance.compareTo(new BigDecimal("85")) < 0,
                "高纬度东西向距离应约 78 公里，实际算出 " + distance);
    }

    @Test
    @DisplayName("低纬度地区东西向距离按 cos 修正（约 102 公里而非 111）")
    void lowLatitudeDistanceNearFull() {
        BigDecimal distance = areaService.distanceKm(
                new BigDecimal("113.2644000"), new BigDecimal("23.1291000"),
                new BigDecimal("114.2644000"), new BigDecimal("23.1291000"));
        assertNotNull(distance);
        // 广州在北纬 23.13°，东西向 1 度 ≈ 111.32 × cos(23.13°) ≈ 102.3 公里。
        // 不做 cos 修正会算成 111 公里，围栏整体外扩约 9%
        assertTrue(distance.compareTo(new BigDecimal("100")) > 0
                && distance.compareTo(new BigDecimal("105")) < 0,
                "北纬 23° 东西向 1 度约 102 公里，实际算出 " + distance);
    }

    @Test
    @DisplayName("赤道地区东西向 1 度约 111 公里（cos 趋近 1）")
    void equatorDistanceAboutFull() {
        BigDecimal distance = areaService.distanceKm(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ZERO);
        assertNotNull(distance);
        assertTrue(distance.compareTo(new BigDecimal("108")) > 0
                && distance.compareTo(new BigDecimal("114")) < 0,
                "赤道上东西向 1 度约 111 公里，实际算出 " + distance);
    }

    @Test
    @DisplayName("纬度方向距离不受 cos 修正影响")
    void northSouthDistanceUnaffected() {
        BigDecimal distance = areaService.distanceKm(
                new BigDecimal("113.2644000"), new BigDecimal("23.1291000"),
                new BigDecimal("113.2644000"), new BigDecimal("23.2291000"));
        assertNotNull(distance);
        // 0.1 度纬度 ≈ 11.1 公里
        assertTrue(distance.compareTo(new BigDecimal("10")) > 0
                && distance.compareTo(new BigDecimal("12")) < 0,
                "南北向 0.1 度约 11 公里，实际算出 " + distance);
    }

    @Test
    @DisplayName("同一点距离为 0")
    void samePointZeroDistance() {
        BigDecimal distance = areaService.distanceKm(
                new BigDecimal("113.2644000"), new BigDecimal("23.1291000"),
                new BigDecimal("113.2644000"), new BigDecimal("23.1291000"));
        assertNotNull(distance);
        // 距离保留一位小数，scale 与 BigDecimal.ZERO 不同，必须用 compareTo 判等
        assertEquals(0, distance.compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("坐标为 null 返回 null 距离")
    void nullCoordinateReturnsNull() {
        assertEquals(null, areaService.distanceKm(null, new BigDecimal("23"), new BigDecimal("113"), null));
    }

    // ===== 围栏类型 =====

    @Test
    @DisplayName("area_type=none 短路为全城可服务")
    void noneAreaShortCircuits() {
        areas.add(noneArea("全国"));
        // 有一条 none 就等于取消限制，不该逐个围栏算
        assertTrue(areaService.inAnyArea(new BigDecimal("121.4737000"), new BigDecimal("31.2304000")));
    }

    @Test
    @DisplayName("行政区围栏由前端判定，服务端不猜")
    void districtAreaDeferredToFrontend() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setId(9L);
        area.setAreaType("district");
        area.setDistrictCodes("[\"440100\"]");
        areas.add(area);
        // 在服务端重写点面/行政区判定算法，极易与前端算得不一致，
        // 而「服务端说不含、画的范围却包含」是最难排查的一类问题
        assertFalse(areaService.inAnyArea(new BigDecimal("113.2644000"), new BigDecimal("23.1291000")));
    }

    @Test
    @DisplayName("多边形围栏由前端判定")
    void polygonAreaDeferredToFrontend() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setId(10L);
        area.setAreaType("polygon");
        area.setPolygonGeojson("{\"type\":\"Polygon\",\"coordinates\":[]}");
        areas.add(area);
        assertFalse(areaService.inAnyArea(new BigDecimal("113.2644000"), new BigDecimal("23.1291000")));
    }

    @Test
    @DisplayName("围栏集合为空时判不可服务")
    void emptyAreaListNotServiceable() {
        assertFalse(areaService.inArea(new BigDecimal("113.0"), new BigDecimal("23.0"), new ArrayList<>()));
    }

    @Test
    @DisplayName("坐标缺失不判命中（避免派单到隔壁区）")
    void nullCoordinateNotMatched() {
        areas.add(radiusArea("城区", "113.2644000", "23.1291000", 50));
        // 报修地址没定位成功就派单，师傅到了发现是隔壁区，
        // 比「派不出去」更糟
        assertFalse(areaService.inAnyArea(null, null));
    }

    @Test
    @DisplayName("半径配置不完整按不命中处理")
    void incompleteRadiusNotMatched() {
        FeRsvServiceArea area = radiusArea("城区", "113.2644000", "23.1291000", 0);
        areas.add(area);
        assertFalse(areaService.inAnyArea(new BigDecimal("113.2644000"), new BigDecimal("23.1291000")));
    }

    @Test
    @DisplayName("多个围栏任一命中即可服务")
    void anyAreaMatched() {
        areas.add(radiusArea("广州", "113.2644000", "23.1291000", 5));
        areas.add(radiusArea("深圳", "114.0579000", "22.5431000", 5));
        assertTrue(areaService.inAnyArea(new BigDecimal("114.0579000"), new BigDecimal("22.5431000")));
    }

    // ===== 保存校验 =====

    @Test
    @DisplayName("半径围栏缺圆心被拒")
    void saveRadiusRequiresCenter() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("城区");
        area.setAreaType("radius");
        area.setRadiusKm(5);
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    @Test
    @DisplayName("半径围栏缺半径被拒")
    void saveRadiusRequiresRadius() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("城区");
        area.setAreaType("radius");
        area.setCenterLng(new BigDecimal("113.2644000"));
        area.setCenterLat(new BigDecimal("23.1291000"));
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    @Test
    @DisplayName("半径超出上限被拒")
    void saveRadiusExceedsLimit() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("全球");
        area.setAreaType("radius");
        area.setCenterLng(new BigDecimal("113.2644000"));
        area.setCenterLat(new BigDecimal("23.1291000"));
        area.setRadiusKm(999999);
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    @Test
    @DisplayName("行政区围栏缺区码被拒")
    void saveDistrictRequiresCodes() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("广州");
        area.setAreaType("district");
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    @Test
    @DisplayName("行政区围栏空数组被拒")
    void saveDistrictEmptyArray() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("广州");
        area.setAreaType("district");
        area.setDistrictCodes("[]");
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    @Test
    @DisplayName("多边形围栏缺 GeoJSON 被拒")
    void savePolygonRequiresGeojson() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("科技园");
        area.setAreaType("polygon");
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    @Test
    @DisplayName("未知围栏类型被拒")
    void saveUnknownTypeRejected() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("X");
        area.setAreaType("hexagon");
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    @Test
    @DisplayName("none 类型无需额外字段即可保存")
    void saveNoneOk() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("全国");
        assertNotNull(areaService.save(area));
    }

    @Test
    @DisplayName("名称为空被拒")
    void saveRejectsBlankName() {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setName("  ");
        assertThrows(ServiceException.class, () -> areaService.save(area));
    }

    // ===== 资产（在保判定 / 派单校验）=====

    @Test
    @DisplayName("在保资产可派单")
    void inWarrantyDispatchable() {
        AssetApplicationService assetService = new AssetApplicationService(assetRepository);
        assetRepository.add(asset("A001", "0", LocalDateTime.now().plusDays(30)));
        assertTrue(assetService.inWarranty(assetRepository.selectById(1L), LocalDateTime.now()));
        assertNotNull(assetService.requireDispatchable(1L));
    }

    @Test
    @DisplayName("报废设备拒绝派单")
    void scrappedNotDispatchable() {
        // 派出一张永远修不好的工单，代价比拒单高
        AssetApplicationService assetService = new AssetApplicationService(assetRepository);
        assetRepository.add(asset("A001", "2", LocalDateTime.now().plusDays(30)));
        assertThrows(ServiceException.class, () -> assetService.requireDispatchable(1L));
    }

    @Test
    @DisplayName("停用设备拒绝派单")
    void disabledNotDispatchable() {
        AssetApplicationService assetService = new AssetApplicationService(assetRepository);
        assetRepository.add(asset("A001", "1", LocalDateTime.now().plusDays(30)));
        assertThrows(ServiceException.class, () -> assetService.requireDispatchable(1L));
    }

    @Test
    @DisplayName("过保设备超出保修判定")
    void outOfWarranty() {
        AssetApplicationService assetService = new AssetApplicationService(assetRepository);
        assetRepository.add(asset("A001", "0", LocalDateTime.now().minusDays(1)));
        FeRsvAsset stored = assetRepository.selectById(1L);
        assertFalse(assetService.inWarranty(stored, LocalDateTime.now()));
        // 过保不影响派单，只是不能享受保修
        assertNotNull(assetService.requireDispatchable(1L));
    }

    @Test
    @DisplayName("设备不存在拒绝派单")
    void unknownAssetNotDispatchable() {
        AssetApplicationService assetService = new AssetApplicationService(assetRepository);
        assertThrows(ServiceException.class, () -> assetService.requireDispatchable(999L));
    }

    @Test
    @DisplayName("assetId 为 null 表示不针对具体设备，直接放过")
    void nullAssetIdAllowed() {
        AssetApplicationService assetService = new AssetApplicationService(assetRepository);
        assertEquals(null, assetService.requireDispatchable(null));
    }

    private FeRsvServiceArea radiusArea(String name, String lng, String lat, int radiusKm) {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setId((long) areas.size() + 1);
        area.setName(name);
        area.setAreaType("radius");
        area.setCenterLng(new BigDecimal(lng));
        area.setCenterLat(new BigDecimal(lat));
        area.setRadiusKm(radiusKm);
        area.setStatus("0");
        area.setDelFlag("0");
        return area;
    }

    private FeRsvServiceArea noneArea(String name) {
        FeRsvServiceArea area = new FeRsvServiceArea();
        area.setId((long) areas.size() + 1);
        area.setName(name);
        area.setAreaType("none");
        area.setStatus("0");
        area.setDelFlag("0");
        return area;
    }

    private FeRsvAsset asset(String no, String status, LocalDateTime warrantyEnd) {
        FeRsvAsset a = new FeRsvAsset();
        a.setId(1L);
        a.setAssetNo(no);
        a.setAssetName("测试设备");
        a.setStatus(status);
        a.setWarrantyEnd(warrantyEnd);
        a.setDelFlag("0");
        return a;
    }

    private class StubAreaRepository implements FeRsvServiceAreaRepository {

        @Override
        public FeRsvServiceArea selectById(Long id) {
            return areas.stream().filter(a -> a.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvServiceArea> listEnabled() {
            return areas.stream().filter(a -> "0".equals(a.getStatus())).toList();
        }

        @Override
        public List<FeRsvServiceArea> listAll() {
            return new ArrayList<>(areas);
        }

        @Override
        public Long insert(FeRsvServiceArea area) {
            if (area.getId() == null) {
                area.setId((long) (areas.size() + 100));
            }
            areas.add(area);
            return area.getId();
        }

        @Override
        public int update(FeRsvServiceArea area) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return areas.removeIf(a -> a.getId().equals(id)) ? 1 : 0;
        }

        /** 本类用例只测围栏判定与增删改，分页检索不在覆盖面内，返回空页即可 */
        @Override
        public IPage<FeRsvServiceArea> selectPage(IPage<FeRsvServiceArea> page, String keyword) {
            return page;
        }
    }

    private class StubAssetRepository implements FeRsvAssetRepository {

        private final List<FeRsvAsset> store = new ArrayList<>();

        @Override
        public FeRsvAsset selectByAssetNo(String assetNo) {
            return store.stream().filter(a -> assetNo.equals(a.getAssetNo())).findFirst().orElse(null);
        }

        @Override
        public FeRsvAsset selectById(Long id) {
            return store.stream().filter(a -> a.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<FeRsvAsset> selectByIds(List<Long> ids) {
            return store.stream().filter(a -> ids.contains(a.getId())).toList();
        }

        @Override
        public List<FeRsvAsset> listByCategoryPrefix(String categoryPath) {
            return new ArrayList<>(store);
        }

        @Override
        public List<FeRsvAsset> listWarrantyExpiringBefore(LocalDateTime deadline, int limit) {
            return store.stream().limit(limit).toList();
        }

        @Override
        public com.baomidou.mybatisplus.core.metadata.IPage<FeRsvAsset> selectPage(
                com.baomidou.mybatisplus.core.metadata.IPage<FeRsvAsset> page,
                String categoryPath, Long deptId, String status, String keyword) {
            throw new UnsupportedOperationException("本测试不涉及分页");
        }

        @Override
        public Long insert(FeRsvAsset asset) {
            if (asset.getId() == null) {
                asset.setId((long) (store.size() + 100));
            }
            store.add(asset);
            return asset.getId();
        }

        @Override
        public int update(FeRsvAsset asset) {
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            return store.removeIf(a -> a.getId().equals(id)) ? 1 : 0;
        }

        @Override
        public boolean existsByAssetNo(String assetNo, Long excludeId) {
            return store.stream().anyMatch(a -> assetNo.equals(a.getAssetNo())
                    && (excludeId == null || !excludeId.equals(a.getId())));
        }

        /** 供测试预置数据 */
        void add(FeRsvAsset asset) {
            store.add(asset);
        }
    }
}
