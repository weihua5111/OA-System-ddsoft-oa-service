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
     * PC 首页消息列表（readFlag/模块/功能/内容过滤 + 物理分页）。
     * <p>20261121-chenweihua：返回 {data: 当前页记录, totalCount: 总条数}；
     * domain 层不引入 MyBatis-Plus 类型，分页对象在 infrastructure 实现内构建。</p>
     */
    Map<String, Object> findPcTotalNoticeList(String userId, String optionType, String readFlag,
            String moduleCode, String functionCode, String content, Integer pageNo, Integer pageSize);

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
     * 20261121-chenweihua：把「某发送人发给某接收人」的流程通知（待办 201 / 抄送 204）批量标记已读。
     * <p>
     * 用途：IM 助手会话被阅读后，镜像联动读掉对应的 OA 流程通知行（fe_oa_notice），
     * 保证通知中心角标与助手会话未读同口径。仅命中未读且未删除的行，单条 UPDATE。
     *
     * @param toUserId   接收人 userId（当前读者）
     * @param fromUserId 发送人 userId（流程通知的发送人 = 助手账号）
     * @return 实际标记已读的行数
     */
    int markFlowNoticesReadBySender(String toUserId, String fromUserId);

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
