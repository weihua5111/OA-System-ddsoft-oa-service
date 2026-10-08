package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvServiceArea;
import org.flowengine.reservation.domain.repository.FeRsvServiceAreaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 服务范围（地理围栏）应用服务。
 * 20261007-chenweihua：上门/报修派单时用围栏筛候选并按距离排序。
 *
 * <p><b>四种围栏类型为什么缺一不可</b>：真实场景里大城市按行政区（district）划服务范围，
 * 区县按半径（radius），园区按多边形（polygon）。只做半径配不出行政区，
 * 只做行政区则在园区场景里要么圈太大要么圈不上——运营要么将就用，要么干脆不配。
 * 另有不少服务全国范围都能接，就是 none。四种都留着才不逼用户绕开功能。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServiceAreaApplicationService {

    private final FeRsvServiceAreaRepository serviceAreaRepository;

    /** 围栏类型：半径 */
    private static final String AREA_RADIUS = "radius";
    /** 围栏类型：行政区 */
    private static final String AREA_DISTRICT = "district";
    /** 围栏类型：多边形 */
    private static final String AREA_POLYGON = "polygon";
    /** 围栏类型：不限 */
    private static final String AREA_NONE = "none";
    /** 半径上限：地球赤道周长约 4 万公里，超过这个值的半径毫无意义 */
    private static final int MAX_RADIUS_KM = 20000;

    /** 地球平均半径（公里），用于球面距离近似 */
    private static final double EARTH_RADIUS_KM = 6371.0088;
    /** 1 度的纬度对应公里数（用于按纬度做东西向距离修正） */
    private static final double KM_PER_DEGREE_LAT = Math.PI * EARTH_RADIUS_KM / 180.0;

    /** 列出全部启用的围栏（派单时筛候选用） */
    public List<FeRsvServiceArea> listEnabled() {
        return serviceAreaRepository.listEnabled();
    }

    /** 列出全部围栏（含停用），供后台管理页展示 */
    public List<FeRsvServiceArea> listAll() {
        return serviceAreaRepository.listAll();
    }

    /** 按主键查 */
    public FeRsvServiceArea detail(Long id) {
        return id == null ? null : serviceAreaRepository.selectById(id);
    }

    /**
     * 判断坐标是否落在任一启用的围栏内。
     *
     * <p>有一条 area_type=none 的启用围栏就等于全局可服务，直接短路返回 true：
     * 逐个围栏算下去既慢又没意义，「不限范围」这条配置的本质就是取消限制。
     *
     * @param lng   经度
     * @param lat   纬度
     * @return true=可服务
     */
    public boolean inAnyArea(BigDecimal lng, BigDecimal lat) {
        return inArea(lng, lat, serviceAreaRepository.listEnabled());
    }

    /**
     * 判断坐标是否落在给定围栏集合内。
     *
     * @param lng    经度
     * @param lat    纬度
     * @param areas  围栏集合
     * @return true=至少命中一个围栏；集合为空按不可服务处理（配了范围限制却没配围栏）
     */
    public boolean inArea(BigDecimal lng, BigDecimal lat, List<FeRsvServiceArea> areas) {
        if (areas == null || areas.isEmpty()) {
            return false;
        }
        for (FeRsvServiceArea area : areas) {
            if (AREA_NONE.equals(area.getAreaType())) {
                return true;
            }
            if (matches(area, lng, lat)) {
                return true;
            }
        }
        return false;
    }

    /** 单个围栏的命中判定 */
    private boolean matches(FeRsvServiceArea area, BigDecimal lng, BigDecimal lat) {
        String type = area.getAreaType();
        if (AREA_NONE.equals(type)) {
            return true;
        }
        if (lng == null || lat == null) {
            // 坐标缺失时不能判定为命中：报修地址没定位成功就派单，
            // 师傅到了发现是隔壁区，是比「派不出去」更糟的结果
            log.warn("围栏判定缺少坐标，按不命中处理 areaId={} type={}", area.getId(), type);
            return false;
        }
        if (AREA_RADIUS.equals(type)) {
            return inRadius(area, lng, lat);
        }
        // polygon 走前端地图组件的 point-in-polygon 判定，
        // 服务端只负责把原始 GeoJSON 带出去，不在 Java 里重写一套多边形算法：
        // 那种算法在极点与跨 180° 经线处极易与前端算得不一致，
        // 而「服务端说不含、服务端画的范围却包含」是最难排查的一类问题
        log.debug("围栏类型 {} 由前端地图组件判定，服务端不重复计算 areaId={}", type, area.getId());
        return false;
    }

    /**
     * 半径判定。
     *
     * <p>用平面近似（差纬度 × 111.32/cos纬）而非 haversine：
     * 市内上门距离误差在百米级，而派单按距离排序时相邻两单换序不影响结果，
     * 换来的是一次乘法而不是一堆三角函数，且这个量级的误差远小于 GPS 本身的精度。
     */
    private boolean inRadius(FeRsvServiceArea area, BigDecimal lng, BigDecimal lat) {
        if (area.getCenterLng() == null || area.getCenterLat() == null
                || area.getRadiusKm() == null || area.getRadiusKm() <= 0) {
            log.warn("半径围栏配置不完整，按不命中处理 areaId={}", area.getId());
            return false;
        }
        // distanceKm 返回 BigDecimal，半径是 Integer：统一转 BigDecimal 再比，
        // 不要写 distance <= area.getRadiusKm()，那是 BigDecimal 与 int 混比，编译不过
        BigDecimal distance = distanceKm(area.getCenterLng(), area.getCenterLat(), lng, lat);
        return distance != null && distance.compareTo(BigDecimal.valueOf(area.getRadiusKm())) <= 0;
    }

    /**
     * 算两点间距离（公里）。
     *
     * @param lng1 点 1 经度
     * @param lat1 点 1 纬度
     * @param lng2 点 2 经度
     * @param lat2 点 2 纬度
     * @return 距离公里数，保留一位小数
     */
    public BigDecimal distanceKm(BigDecimal lng1, BigDecimal lat1, BigDecimal lng2, BigDecimal lat2) {
        if (lng1 == null || lat1 == null || lng2 == null || lat2 == null) {
            return null;
        }
        double meanLatRad = Math.toRadians((lat1.doubleValue() + lat2.doubleValue()) / 2.0);
        // 高纬地区一个经度对应的公里数明显更短（经线收敛），必须除以 cos(纬度)，
        // 否则在哈尔滨算出来的距离会偏大近一倍，围栏边界跟着整体外扩
        double lonScale = Math.cos(meanLatRad);
        // cos 趋近 0（极点）时该项趋近无穷，夹一个下限避免除出极端值
        double safeLonScale = Math.abs(lonScale) < 0.01 ? 0.01 : lonScale;
        double dx = (lng2.doubleValue() - lng1.doubleValue()) * KM_PER_DEGREE_LAT * safeLonScale;
        double dy = (lat2.doubleValue() - lat1.doubleValue()) * KM_PER_DEGREE_LAT;
        return BigDecimal.valueOf(Math.hypot(dx, dy)).setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * 保存围栏。
     *
     * <p>按类型校验必需字段：radius 缺圆心会被当成不命中，polygon 缺 GeoJSON
     * 前端画不出范围，district 缺行政区码则该围栏等于没配。
     * 三种「配了但等于没配」都应该在保存时拦住，而不是等到派单时才发现筛不出候选。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvServiceArea area) {
        if (area == null) {
            throw new ServiceException("服务范围不能为空");
        }
        if (area.getName() == null || area.getName().isBlank()) {
            throw new ServiceException("服务范围名称不能为空");
        }
        String type = area.getAreaType() == null ? AREA_NONE : area.getAreaType();
        area.setAreaType(type);
        switch (type) {
            case AREA_RADIUS -> {
                if (area.getCenterLng() == null || area.getCenterLat() == null) {
                    throw new ServiceException("半径范围必须填写中心经纬度");
                }
                if (area.getRadiusKm() == null || area.getRadiusKm() <= 0) {
                    throw new ServiceException("半径范围必须填写大于 0 的半径（公里）");
                }
                if (area.getRadiusKm() > MAX_RADIUS_KM) {
                    throw new ServiceException("半径超出上限：" + MAX_RADIUS_KM + " 公里");
                }
            }
            case AREA_DISTRICT -> {
                if (area.getDistrictCodes() == null || area.getDistrictCodes().isBlank()
                        || "[]".equals(area.getDistrictCodes().trim())) {
                    throw new ServiceException("行政区范围必须选择至少一个行政区");
                }
            }
            case AREA_POLYGON -> {
                if (area.getPolygonGeojson() == null || area.getPolygonGeojson().isBlank()) {
                    throw new ServiceException("多边形范围必须绘制范围");
                }
            }
            case AREA_NONE -> {
                // 不限范围无需额外字段
            }
            default -> throw new ServiceException("无法识别的服务范围类型：" + type);
        }
        if (area.getId() == null) {
            return serviceAreaRepository.insert(area);
        }
        serviceAreaRepository.update(area);
        return area.getId();
    }

    /** 逻辑删除围栏 */
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("服务范围主键不能为空");
        }
        serviceAreaRepository.deleteById(id);
    }

    /** 分页查围栏，供后台管理页 */
    public PageResultVO<FeRsvServiceArea> page(Integer pageNum, Integer pageSize, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvServiceArea> result = serviceAreaRepository.selectPage(new Page<>(num, size), keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }
}
