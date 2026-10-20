package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.common.mybatis.handler.TolerantLocalDateTimeTypeHandler;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 最近使用应用表 newtab_recent_app
 * 20260515-陈伟华-记录用户最近使用的应用
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Data
@EqualsAndHashCode(callSuper = true)
// 20261020-chenweihua-autoResultMap = true：让 MyBatis-Plus 生成带字段级 typeHandler 的 resultMap，
// 否则 @TableField(typeHandler=...) 只在 XML resultMap 里生效，selectList 仍走默认 TypeHandler。
@TableName(value = "newtab_recent_app", autoResultMap = true)
public class NewtabRecentApp extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // 表无 create_dept 列且 create_by 为 varchar，与 BaseEntity 的 Long 审计字段不符
    // （SELECT 会拼出不存在的 create_dept 导致整查询 500），参照 NewtabPageSettings 屏蔽
    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long updateBy;

    /**
     * 应用ID
     */
    private Long appId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 使用次数
     */
    private Integer useCount;

    /**
     * 最后使用时间
     *
     * <p>20261020-chenweihua-这一列在 dev 库里是 {@code timestamp with time zone}，
     * 是 newtab_* / ec_* 几十张表里<b>唯一</b>一个带时区的列（其余全是 {@code timestamp without time zone}）。
     * MyBatis 默认的 {@code LocalDateTimeTypeHandler} 读列走
     * {@code rs.getObject(col, LocalDateTime.class)}，对 timestamptz 直接抛
     * "Cannot convert the column of type TIMESTAMPTZ to requested type java.time.LocalDateTime"
     * ⇒ {@code GET /newtab/recent-app/list} 整条查询 500，
     * 表现是「最近使用应用写进去了（POST /record 返回 200），但列表读不出来」，
     * 客户端只能拿到空列表，等于最近使用记录在换电脑后完全不可见。</p>
     *
     * <p>这里挂容错型 TypeHandler：{@code rs.getObject()} 对 timestamp / timestamptz
     * 两种列型都返回 {@code java.sql.Timestamp}，两种列型通吃，不需要改表结构。</p>
     */
    @TableField(typeHandler = TolerantLocalDateTimeTypeHandler.class)
    private LocalDateTime lastUseTime;

    /**
     * 来源:pc/mobile
     */
    private String source;

    /**
     * 删除标志:0-正常 1-已删除
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
