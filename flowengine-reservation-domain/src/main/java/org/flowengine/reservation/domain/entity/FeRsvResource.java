package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 受约资源（人/空间/物品/名额池）。
 * 20261007-chenweihua：对应 fe_rsv_resource。库存与展示两个维度分离——
 * 同一位工程师（person）既可以是某个服务的受约人（按 service_id 关联），也可以被多个服务复用。
 *
 * <p><b>resourceType 与 resourceKind 分工</b>：resourceType 是库存语义（person/asset/virtual），
 * resourceKind 是展示语义（person/room/vehicle/equipment/site/quota），两者正交——
 * 一张「会议室」的库存语义是空间（asset），展示语义是 room，不能混为一谈。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_resource")
public class FeRsvResource implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属服务 */
    private Long serviceId;

    /** 库存语义：person/asset/virtual */
    private String resourceType;

    /** 展示语义：person/room/vehicle/equipment/site/quota */
    private String resourceKind;

    /** 引用类型：sys_user/org_unit/asset 等 */
    private String refType;

    /** 引用主键（如 sys_user.id） */
    private Long refId;

    /** 关联用户（person 类型时即受约人） */
    private Long userId;

    /** 资源名称 */
    private String name;

    /** 资源编码 */
    private String code;

    /** 头衔/职称展示用 */
    private String title;

    /** 头像 oss id */
    private Long avatar;

    /** 简介 */
    private String intro;

    /** 所属部门 */
    private Long deptId;

    /** 位置描述 */
    private String location;

    /** 容量（空间/名额池用） */
    private Integer capacity;

    /** 每日名额上限（名额池用） */
    private Integer dailyQuota;

    /** 标签（skill/region/level），JSON 数组文本 */
    private String tags;

    /** 状态：enabled/disabled */
    private String status;

    /** 排序，越小越靠前 */
    private Integer sort;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
