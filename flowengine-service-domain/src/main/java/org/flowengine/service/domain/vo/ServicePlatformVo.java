package org.flowengine.service.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.service.domain.entity.ServicePlatform;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务平台视图对象
 */
@Data
@AutoMapper(target = ServicePlatform.class)
public class ServicePlatformVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 平台ID */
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

    /** 平台类型 */
    private Integer platformType;

    /** 平台类型名称 */
    private String platformTypeName;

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

    /** 标签列表 */
    private List<String> tagList;

    /** 状态 */
    private String status;

    /** 排序 */
    private Integer sort;

    /** 浏览量 */
    private Long views;

    /** 申请数量 */
    private Long applyCount;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;
}
