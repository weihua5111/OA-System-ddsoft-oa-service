package org.flowengine.reservation.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261009-chenweihua
 * FeRsvServiceArea 持久化对象（fe_rsv_service_area）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持零 MyBatis 依赖的纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_area")
public class FeRsvServiceAreaPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String areaType;

    private BigDecimal centerLng;

    private BigDecimal centerLat;

    private Integer radiusKm;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String districtCodes;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String polygonGeojson;

    private String remark;

    private String status;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

}
