package org.flowengine.community.infrastructure.info.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.info.persistence.InfoNoticePO;

import java.util.List;
import java.util.Map;

/**
 * 信息通知公告 Mapper
 *
 * @author flowengine
 * @since JDK 25
 */
@Mapper
public interface InfoNoticeMapper extends BaseMapper<InfoNoticePO> {

    /**
     * 管理端公告分页（回查接收人姓名 + 全员公告已读人数）
     * <p>
     * 参数（Map）：keyword 标题关键字、type 消息类型、scope（broadcast=仅全员公告，
     * personal=仅个人消息，空=不限）、offset/limit 分页。
     */
    List<Map<String, Object>> selectNoticePage(@Param("params") Map<String, Object> params);

    /** 管理端公告分页总数（与 selectNoticePage 同一套条件） */
    long selectNoticePageCount(@Param("params") Map<String, Object> params);

    /**
     * 当前用户未读的全员公告条数（逐人 NOT EXISTS 判定）
     *
     * @param userId 当前登录用户ID
     */
    long selectBroadcastUnreadCount(@Param("userId") String userId);
}
