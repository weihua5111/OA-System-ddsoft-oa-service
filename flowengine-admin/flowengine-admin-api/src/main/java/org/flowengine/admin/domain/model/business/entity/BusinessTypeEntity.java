package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 业务类型实体（market_business_type）
 *
 * <p>20261214-恢复：原 {@code org.flowengine.market.infrastructure.persistence.BusinessTypePO}
 * 随 8cf7a1ca0「下线 flowengine-market 五模块」被删，但表与数据都还在库里（10 条），
 * 前端 /app-classify 与 /app-classify/business-type 仍在调用 /hhy/business-type/*，
 * 因此按本模块（flowengine-admin）的 DDD 约定重建实体、Mapper、Service、Controller。</p>
 *
 * <p>租户列 tenant_id 不在实体里声明：全局 TenantLineInnerInterceptor 会为未豁免表
 * 自动注入查询条件与 INSERT 列值（见 PlusTenantLineHandler#ignoreInsert）。</p>
 */
@Data
@Accessors(chain = true)
@TableName("market_business_type")
public class BusinessTypeEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（存量数据混有自增小 ID 与雪花 ID，新增统一走雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 业务类型名称 */
    private String name;

    /** 业务类型编码（sys_app_classify.business_type 存的就是它） */
    private String code;

    /** 图标 */
    private String icon;

    /** 颜色 */
    private String color;

    /** 排序 */
    private Integer sort;

    /** 状态：0-禁用，1-启用 */
    private Integer status;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志：0-存在，1-删除 */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
