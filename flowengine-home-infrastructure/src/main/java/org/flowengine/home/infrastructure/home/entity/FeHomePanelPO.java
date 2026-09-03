package org.flowengine.home.infrastructure.home.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 首页面板配置持久化对象。
 *
 * <p>归属基础设施层（Infrastructure），与表 {@code fe_home_panel} 一一对应。
 * 字段完全对齐当前 XML 维护的列，删除多余的脏字段。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@TableName("fe_home_panel")
public class FeHomePanelPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键，雪花算法生成 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 面板编码，全局唯一 */
    private String panelCode;

    /** 面板名称 */
    private String panelName;

    /** 面板配置 JSON 字符串 */
    private String panelConfig;

    /** 是否默认面板：1=默认 0=非默认 */
    private String isDefault;

    /** 所属用户 ID；用户未登录时存空串视为全局默认面板 */
    private String userId;

    /** 创建人，MetaObjectHandler 在 insert 时填充 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间，MetaObjectHandler 在 insert 时填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0=正常 1=删除） */
    @TableLogic
    private String delFlag;

    /** 租户编码，多租户隔离字段 */
    private String tenantCode;
}
