package org.flowengine.common.core.domain.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.flowengine.common.core.domain.dto.PostDTO;
import org.flowengine.common.core.domain.dto.RoleDTO;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Set;

/**
 * 登录用户身份权限
 *
 * @author 陈伟华
 */
@Data
@NoArgsConstructor
public class LoginUser implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 租户ID
     */
    private String tenantId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 部门ID
     */
    private Long deptId;

    /**
     * 部门类别编码
     */
    private String deptCategory;

    /**
     * 部门名
     */
    private String deptName;

    /**
     * 用户唯一标识
     */
    private String token;

    /**
     * 用户类型
     */
    private String userType;

    /**
     * 登录时间
     */
    private Long loginTime;

    /**
     * 过期时间
     */
    private Long expireTime;

    /**
     * 登录IP地址
     */
    private String ipaddr;

    /**
     * 登录地点
     */
    private String loginLocation;

    /**
     * 浏览器类型
     */
    private String browser;

    /**
     * 操作系统
     */
    private String os;

    /**
     * 菜单权限
     */
    private Set<String> menuPermission;

    /**
     * 角色权限
     */
    private Set<String> rolePermission;

    /**
     * 用户名
     */
    private String username;

    /**
     * 用户昵称
     */
    private String nickname;

    /**
     * 角色对象
     */
    private List<RoleDTO> roles;

    /**
     * 岗位对象
     */
    private List<PostDTO> posts;

    /**
     * 数据权限 当前角色ID
     */
    private Long roleId;

    /**
     * 客户端
     */
    private String clientKey;

    /**
     * 客户端 ID
     *
     * <p>与 {@link #clientKey} 是两个不同字段：clientKey 是 sys_client 表里的短标识
     * （"pc" / "app"），clientId 是 32 位十六进制串。前端每次请求都带 clientid 头与
     * clientid 查询参数，取值来自 VITE_APP_CLIENT_ID，存的正是 clientId。
     * token extra 里的 clientid 必须写 clientId，写成 clientKey 会让
     * PlusWebSocketInterceptor 的「客户端ID与Token不匹配」校验拒掉握手。</p>
     *
     * <p>此前 LoginHelper.login() 往 extra 写的是 clientKey，而各 AuthStrategy
     * 写的是 clientId，同一含义存在两套口径；令牌内存化后 /auth/refresh
     * 成为主要签发入口，握手被大面积拒绝。</p>
     *
     * <p>开发时间：2026-10-05
     * 作者：chenweihua</p>
     */
    private String clientId;

    /**
     * 设备类型
     */
    private String deviceType;

    /**
     * 获取登录id
     */
    public String getLoginId() {
        if (userType == null) {
            throw new IllegalArgumentException("用户类型不能为空");
        }
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        return userType + ":" + userId;
    }

}
