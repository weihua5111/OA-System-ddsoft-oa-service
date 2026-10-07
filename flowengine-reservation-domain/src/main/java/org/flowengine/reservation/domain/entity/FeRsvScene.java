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
import java.time.LocalDateTime;

/**
 * 预约服务场景分类。
 * 20261007-chenweihua：P2-27 聚合时需要读场景级feature_flags，
 * 而本表此前只有 DDL 没有实体与仓储。
 *
 * <p><b>featureFlags 是场景级差异配置而非服务级</b>：同一场景下的所有服务共享一套开关，
 * 服务级的差异走 {@code fe_rsv_service} 自己的列。这样运营改「访客场景一律要实名」
 * 时改一处，而不是逐个服务去点。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_scene")
public class FeRsvScene implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 父场景，0 表示顶级 */
    private Long parentId;

    private String code;

    private String name;

    private String icon;

    private Long cover;

    private String intro;

    /**
     * 场景级差异开关，jsonb。
     * DDL 注释点名的键：apply_remark / service_form / result_fields /
     * checkin_mode / eval_enabled / period_booking / deposit。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String featureFlags;

    private Integer sort;

    /** 0 启用/ 1 停用 */
    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
