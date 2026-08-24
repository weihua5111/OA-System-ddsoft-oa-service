package org.flowengine.domain.cqrs.query.user;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.domain.cqrs.query.IQuery;

/**
 * 用户查询对象
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
@Accessors(chain = true)
public class UserQuery implements IQuery {

    /** 用户ID */
    private Long userId;

    /** 租户ID */
    private Long tenantId;

    /** 用户账号 */
    private String userName;

    /** 用户昵称 */
    private String nickName;

    /** 手机号码 */
    private String phoneNumber;

    /** 邮箱 */
    private String email;

    /** 用户状态 */
    private String status;

    /** 部门ID */
    private Long deptId;

    /** 关键词 */
    private String keyword;

    /** 角色ID */
    private Long roleId;

    /** 用户ID列表 */
    private java.util.List<Long> userIds;

    /** 排序字段 */
    private String orderBy;

    /** 排序方向 */
    private String sortDirection;

    /** 页码 */
    private int pageNum = 1;

    /** 每页大小 */
    private int pageSize = 10;

    // ==================== 静态工厂方法 ====================

    /**
     * 根据ID查询
     */
    public static UserQuery ofId(Long userId) {
        UserQuery query = new UserQuery();
        query.setUserId(userId);
        return query;
    }

    /**
     * 根据用户名查询
     */
    public static UserQuery ofUserName(String userName) {
        UserQuery query = new UserQuery();
        query.setUserName(userName);
        return query;
    }

    /**
     * 根据手机号查询
     */
    public static UserQuery ofPhone(String phoneNumber) {
        UserQuery query = new UserQuery();
        query.setPhoneNumber(phoneNumber);
        return query;
    }

    /**
     * 根据部门查询
     */
    public static UserQuery ofDeptId(Long deptId) {
        UserQuery query = new UserQuery();
        query.setDeptId(deptId);
        return query;
    }
}
