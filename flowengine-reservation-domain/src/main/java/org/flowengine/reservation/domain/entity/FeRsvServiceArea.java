package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 服务范围（地理围栏）。
 * 20261007-chenweihua：对应 fe_rsv_service_area。上门与报修派单时用它筛候选并按距离排序。
 *
 * <p><b>解决的是「派单到接不到的师傅」</b>：不做地理围栏，系统会把工单派给最近的工程师，
 * 而最近的未必能到——中间隔了条河或绕了段路。围栏让派单先在「够得着」的范围内选。
 *
 * <p><b>四种范围类型的取舍</b>：
 * radius 半径（圆心 + 公里数，实现最简单，覆盖不足时手动加围栏）；
 * district 行政区（按区县编码，覆盖整片区域，依赖行政区划数据是否细到街道级）；
 * polygon 多边形（表达最精确，需要额外维护顶点数据）；
 * none 不限（纯线上服务或全域服务）。
 * 刻意支持四种而不是只做一种：真实场景里大城市用行政区、区县用半径、
 * 特殊园区用多边形，缺任何一种都有一批场景配不出来。
 *
 * <p><b>经纬度用 numeric 而非 double</b>：经纬度是十进制度数，
 * 用浮点存会出现「本该落在围栏内的点判成界外」这类难以复现的边界问题。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_area")
public class FeRsvServiceArea implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    /** 范围类型：radius 半径 / district 行政区 / polygon 多边形 / none 不限 */
    private String areaType;

    /**圆心经度，仅 area_type=radius 时有意义 */
    private BigDecimal centerLng;

    /** 圆心纬度，仅 area_type=radius 时有意义 */
    private BigDecimal centerLat;

    /** 半径（公里），仅 area_type=radius 时有意义 */
    private Integer radiusKm;

    /**
     * 行政区编码 JSON，如 {@code ["310115","310116"]}，仅 area_type=district 时有意义。
     * 落 jsonb 因为区县数量不定。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String districtCodes;

    /**
     * 多边形 GeoJSON，如
     * {@code {"type":"Polygon","coordinates":[[[lng,lat],[lng,lat],...]]}}。
     * 存原始 GeoJSON 而不是抽成经纬度数组，是为了能直接交给前端地图组件渲染，
     * 不必在前端重复实现一次格式转换。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String polygonGeojson;

    private String remark;

    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}