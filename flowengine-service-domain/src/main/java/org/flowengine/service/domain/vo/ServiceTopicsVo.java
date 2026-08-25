package org.flowengine.service.domain.vo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.service.domain.entity.ServiceTopics;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务专题视图对象
 */
@Data
@AutoMapper(target = ServiceTopics.class)
public class ServiceTopicsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 专题ID */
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

    /** 状态 */
    private String status;

    /** 排序 */
    private Integer sort;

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

    /** 用户权限列表 */
    private List<ServiceTopicsUserVo> userList;

    /** 部门ID列表 */
    private List<Long> deptList;

    /** 角色ID列表 */
    private List<Long> roleList;
}
