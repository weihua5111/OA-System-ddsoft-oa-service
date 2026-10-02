package org.flowengine.system.domain;

import lombok.Data;

/**
 * 当前在线会话
 *
 * @author 陈伟华
 */
@Data
public class SysUserOnline {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 会话编号
     */
    private String tokenId;

    /**
     * 部门名称
     */
    private String deptName;

    /**
     * 用户账号
     */
    private String userName;

    /**
     * 客户端
     */
    private String clientKey;

    /**
     * 设备类型
     */
    private String deviceType;

    /**
     * 登录IP地址
     */
    private String ipaddr;

    /**
     * 登录地址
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
     * 登录时间
     */
    private Long loginTime;

    /**
     * 当前会话标记（true=当前登录会话，由后端对比当前 token 得出）
     */
    private Boolean isCurrent;

}
