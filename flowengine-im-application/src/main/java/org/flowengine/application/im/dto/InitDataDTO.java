package org.flowengine.application.im.dto;

import java.util.List;

/**
 * IM完整初始化数据DTO
 * <p>
 * 对标旧后台 /mmLayIMData/initData 接口返回的完整数据结构
 * <p>
 * 包含：
 * - 用户信息
 * - 好友列表（按分组）
 * - 群组列表
 * - 会话列表
 * - 监控会话列表
 * - 小助手列表
 * - 自定义列表
 * - IM配置
 *
 * @author 陈伟华
 * @date 2026-04-05
 */
public record InitDataDTO(
    // 用户信息
    UserInfoDTO mine,

    // 好友列表（按分组）
    List<FriendGroupDTO> friend,

    // 群组列表
    List<GroupDTO> group,

    // 会话列表
    List<SessionDTO> sessions,

    // 监控会话列表（新增）
    List<SessionDTO> monitoringSessions,

    // 小助手列表（新增）
    List<AssistantDTO> assistants,

    // 自定义列表（新增）
    List<CustomListDTO> customLists,

    // IM配置
    ImConfigDTO config
) {

    /**
     * 用户信息DTO
     */
    public record UserInfoDTO(
        String id,
        String username,
        String avatar,
        String sign,
        String status,
        String email,
        String phone,
        String sex
    ) {}

    /**
     * 好友分组DTO
     */
    public record FriendGroupDTO(
        String groupname,
        String id,
        List<UserInfoDTO> list
    ) {}

    /**
     * 会话DTO（兼容前端 LayIM 格式）
     */
    public record SessionDTO(
        String id,
        String type,
        String avatar,
        String name,
        boolean isonline,
        String sign,
        int unread,
        boolean top,
        boolean notDisturb,
        String lastMsgTime,
        boolean show
    ) {}
}
