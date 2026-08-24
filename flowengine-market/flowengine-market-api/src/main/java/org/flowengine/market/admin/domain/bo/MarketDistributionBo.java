package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 市场分配 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketDistributionBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 分配对象类型: 1-用户 2-部门 3-角色 */
    @NotBlank(message = "分配对象类型不能为空")
    private String userType;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 角色ID */
    private Long roleId;

    /** 角色名称 */
    private String roleName;

    /** 菜单ID */
    private Long menuId;

    /** 菜单名称 */
    private String menuName;

    /** 分配类型 */
    private String distributionType;
}
