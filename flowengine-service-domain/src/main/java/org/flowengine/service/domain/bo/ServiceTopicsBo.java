package org.flowengine.service.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.service.domain.entity.ServiceTopics;
import org.flowengine.service.domain.entity.ServiceTopicsUser;

import java.io.Serial;
import java.util.List;

/**
 */
@Data
@EqualsAndHashCode(callSuper = true)
@AutoMapper(target = ServiceTopics.class, reverseConvertGenerate = false)
public class ServiceTopicsBo extends BaseEntity {

    /** 专题ID */
    private Long id;

    /** 综合名称 */
    @NotBlank(message = "综合名称不能为空")
    @Size(max = 100, message = "综合名称长度不能超过100个字符")
    private String comprehensiveName;

    /** 综合栏目ID */
    private Long comprehensiveColumnId;

    /** 综合类型 */
    private String comprehensiveType;

    /** 综合图片 */
    private String comprehensiveImage;

    /** 头部标题 */
    @Size(max = 100, message = "头部标题长度不能超过100个字符")
    private String headTitle;

    /** 头部颜色 */
    private String headColor;

    /** 头部内容 */
    private String headContent;

    /** 头部图片 */
    private String headImage;

    /** 头部类型 */
    private String headType;

    /** Tab名称 */
    private String tabName;

    /** Tab内容 */
    private String tabContent;

    /** Tab图片 */
    private String tabImage;

    /** 右区标题 */
    private String rightTitle;

    /** 右区内容 */
    private String rightContent;

    /** 背景类型 */
    private String backgroundType;

    /** 渐变配置 */
    private String gradient;

    /** 状态 (0-正常 1-停用) */
    private String status;

    /** 排序 */
    private Integer sort;

    /** 用户权限列表 */
    private List<ServiceTopicsUser> userList;

    /** 部门权限列表 */
    private List<Long> deptList;

    /** 角色权限列表 */
    private List<Long> roleList;
}
