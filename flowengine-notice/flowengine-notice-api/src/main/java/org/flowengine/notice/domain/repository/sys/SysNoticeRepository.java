package org.flowengine.notice.domain.repository.sys;

import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;

import java.util.List;
import java.util.Map;

/**
 * 系统通知（FlowEngineSysNotice）仓储接口
 * 定义站内信/消息通知的持久化操作
 *
 * @author 陈伟华 Team
 */
public interface SysNoticeRepository {

    /**
     * 根据ID查询消息
     */
    FlowEngineSysNotice findById(Long id);

    /**
     * 根据用户ID统计未读数
     */
    int countUnread(String toUserId);

    /**
     * 首页未读数统计（按模块）
     */
    List<Map<String, Object>> findUnreadCountList(String userId, String optionType);

    /**
     * 系统消息列表（status='0' 的模块下的消息）
     */
    List<Map<String, Object>> findSystemNoticeList(String userId, String optionType);

    /**
     * 按模块/功能查消息（已读/未读过滤）
     */
    List<Map<String, Object>> findNoticeList(String userId, String toUserId,
            String moduleCode, String functionCode, String readFlag,
            String content, String optionType);

    /**
     * App 首页消息（group by tagName，返回最新一条+统计）
     */
    List<Map<String, Object>> findTotalNoticeList(String userId, String optionType);

    /**
     * PC 首页消息列表（readFlag 过滤）
     */
    List<Map<String, Object>> findPcTotalNoticeList(String userId, String optionType, String readFlag);

    /**
     * 组合查询消息
     */
    List<Map<String, Object>> findNoticeAssemblyList(String userId, String toUserId,
            String moduleCode, String functionCode, String readFlag, String content);

    /**
     * 按 contentUrl 查未读消息
     */
    List<Map<String, Object>> selectByInstId(String contentUrl, String userId);

    /**
     * 全部标记已读
     */
    void markAllAsRead(String userId);

    /**
     * 查询用户所有未读消息ID列表
     */
    List<Long> findUnReadIdList(String userId);

    /**
     * 插入消息
     */
    void insert(FlowEngineSysNotice notice);

    /**
     * 更新消息
     */
    void updateById(FlowEngineSysNotice notice);

    /**
     * 删除消息
     */
    void deleteById(Long id);
}
