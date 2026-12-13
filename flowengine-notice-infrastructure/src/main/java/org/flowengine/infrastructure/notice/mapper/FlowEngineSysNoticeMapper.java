package org.flowengine.infrastructure.notice.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.notice.persistence.FlowEngineSysNoticePO;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;

import java.util.List;
import java.util.Map;

/**
 */
@Mapper
public interface FlowEngineSysNoticeMapper extends BaseMapper<FlowEngineSysNoticePO> {

    /** 按用户+已读状态统计未读数 */
    int countUnread(@Param("toUserId") String toUserId);

    /** 首页未读数统计（按模块） */
    List<Map<String, Object>> findUnreadCountList(
        @Param("userId") String userId,
        @Param("optionType") String optionType);

    /** 系统消息列表（status='0' 的模块下的消息） */
    List<Map<String, Object>> findSystemNoticeList(
        @Param("userId") String userId,
        @Param("optionType") String optionType);

    /** 按模块/功能查消息（已读/未读过滤） */
    List<Map<String, Object>> findNoticeList(
        @Param("userId") String userId,
        @Param("toUserId") String toUserId,
        @Param("moduleCode") String moduleCode,
        @Param("functionCode") String functionCode,
        @Param("readFlag") String readFlag,
        @Param("content") String content,
        @Param("optionType") String optionType);

    /** App 首页消息（group by tagName，返回最新一条+统计） */
    List<Map<String, Object>> findTotalNoticeList(
        @Param("userId") String userId,
        @Param("optionType") String optionType);

    /**
     * PC 首页消息列表（readFlag/模块/功能/内容过滤）。
     * 首参 IPage 触发 MyBatis-Plus 物理分页（自动 COUNT + LIMIT，总数回填 page.total），
     * 避免整表拉回内存；moduleCode/functionCode/content 用于通知页 tab 过滤与搜索。
     */
    List<Map<String, Object>> findPcTotalNoticeList(
        IPage<Map<String, Object>> page,
        @Param("userId") String userId,
        @Param("optionType") String optionType,
        @Param("readFlag") String readFlag,
        @Param("moduleCode") String moduleCode,
        @Param("functionCode") String functionCode,
        @Param("content") String content);

    /** 组合查询消息 */
    List<Map<String, Object>> findNoticeAssemblyList(
        @Param("userId") String userId,
        @Param("toUserId") String toUserId,
        @Param("moduleCode") String moduleCode,
        @Param("functionCode") String functionCode,
        @Param("readFlag") String readFlag,
        @Param("content") String content);

    /** 按 contentUrl 查未读消息 */
    List<Map<String, Object>> selectByInstId(
        @Param("contentUrl") String contentUrl,
        @Param("userId") String userId);

    /** 全部标记已读 */
    void markAllAsRead(@Param("userId") String userId);

    /** 查询用户所有未读消息ID列表 */
    List<Long> findUnReadIdList(@Param("userId") String userId);
}
