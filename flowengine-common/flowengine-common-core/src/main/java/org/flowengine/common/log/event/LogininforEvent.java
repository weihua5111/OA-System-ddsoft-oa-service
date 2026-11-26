package org.flowengine.common.log.event;

import lombok.Data;

import jakarta.servlet.http.HttpServletRequest;
import org.flowengine.common.core.domain.dto.UserOnlineDTO;

import java.io.Serial;
import java.io.Serializable;

/**
 * 登录事件
 * <p>
 * 从 flowengine-common-log 移入 core，避免 satoken→log→satoken 循环依赖。
 * 包名保持不变（org.flowengine.common.log.event），所有引用方无需修改 import。
 *
 * @author 陈伟华
 */

@Data
public class LogininforEvent implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 租户ID
     */
    private String tenantId;

    /**
     * 用户账号
     */
    private String username;

    /**
     * 登录状态 0成功 1失败
     */
    private String status;

    /**
     * 提示消息
     */
    private String message;

    /**
     * 请求体
     */
    private HttpServletRequest request;

    /**
     * 其他参数
     */
    private Object[] args;

    /**
     * 20261127-chenweihua-被下线会话的登录环境快照（可选）。
     * 踢出/顶替事件发生在"操作者"的请求线程里，request 的 IP/UA 属于操作者而非被下线会话；
     * 发布方带上该会话登录时的在线快照后，落库优先取快照里的 IP/地点/浏览器/OS。
     */
    private UserOnlineDTO session;

}
