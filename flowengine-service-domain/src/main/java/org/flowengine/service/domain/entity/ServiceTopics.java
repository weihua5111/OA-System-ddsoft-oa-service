package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;
import org.flowengine.service.domain.entity.ServiceTopicsUser;

import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务专题实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("service_topics")
public class ServiceTopics extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long id;

    /** 综合名称 */
    private String comprehensiveName;

    /** 综合栏目ID */
    private Long comprehensiveColumnId;

    /** 综合类型 */
    private String comprehensiveType;

    /** 综合图片 */
    private String comprehensiveImage;

    /** 头部标题 */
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

    /** 删除标志 (0-存在 1-删除) */
    private String delFlag;

    /** 用户权限列表 */
    @TableField(exist = false)
    private List<ServiceTopicsUser> userList;

    /** 部门权限列表 */
    @TableField(exist = false)
    private List<Long> deptList;

    /** 角色权限列表 */
    @TableField(exist = false)
    private List<Long> roleList;
}
