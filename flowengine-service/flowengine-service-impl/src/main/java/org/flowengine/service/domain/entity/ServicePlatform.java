package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 服务平台实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("service_platform")
public class ServicePlatform extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long id;

    /** 名称 */
    private String name;

    /** Logo */
    private String logo;

    /** 描述 */
    private String description;

    /** 封面图片 */
    private String coverImage;

    /** 背景图片 */
    private String backgroundImage;

    /** 平台类型 (1-内部平台 2-外部平台) */
    private Integer platformType;

    /** 访问地址 */
    private String url;

    /** 联系人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 联系邮箱 */
    private String contactEmail;

    /** 分类ID */
    private Long categoryId;

    /** 标签 (JSON数组) */
    private String tags;

    /** 状态 (0-草稿 1-已发布 2-已下架) */
    private String status;

    /** 排序 */
    private Integer sort;

    /** 浏览量 */
    private Long views;

    /** 申请数量 */
    private Long applyCount;

    /** 删除标志 (0-存在 1-删除) */
    private String delFlag;

    public static final int PLATFORM_TYPE_INTERNAL = 1;
    public static final int PLATFORM_TYPE_EXTERNAL = 2;

    public static final String STATUS_DRAFT = "0";
    public static final String STATUS_PUBLISHED = "1";
    public static final String STATUS_OFFLINE = "2";
}
