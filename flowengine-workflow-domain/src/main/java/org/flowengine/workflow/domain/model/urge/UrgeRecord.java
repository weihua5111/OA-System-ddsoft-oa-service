package org.flowengine.workflow.domain.model.urge;

import org.flowengine.workflow.domain.enums.UrgeResultEnum;

/**
 * 单次催办动作结果（domain 投影）。
 *
 * <p>AD-002 第七批（UrgeApplicationService 注入端口化）：原样搬自
 * {@code UrgeInfraService} 的内嵌 record {@code UrgeRecord}
 * （组件、访问器均不变），应用层与基础设施服务改用本 domain 类型。
 *
 * @param targetUserId   被催办人ID
 * @param targetUserName 被催办人昵称
 * @param result         催办结果枚举
 * @param message        结果消息（前端提示文案）
 */
public record UrgeRecord(
        String targetUserId,
        String targetUserName,
        UrgeResultEnum result,
        String message
) {}