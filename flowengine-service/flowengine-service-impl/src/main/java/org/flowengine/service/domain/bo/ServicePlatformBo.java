package org.flowengine.service.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.service.domain.entity.ServicePlatform;

/**
 * 服务平台业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = ServicePlatform.class, reverseConvertGenerate = false)
public class ServicePlatformBo extends BaseEntity {

    /** 平台ID */
    private Long id;

    /** 名称 */
    @NotBlank(message = "平台名称不能为空")
    @Size(max = 100, message = "平台名称长度不能超过100个字符")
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

    /** 标签 */
    private String tags;

    /** 状态 (0-草稿 1-已发布 2-已下架) */
    private String status;

    /** 排序 */
    private Integer sort;

    /** 页码 */
    private Integer pageNum = 1;

    /** 每页数量 */
    private Integer pageSize = 10;
}
