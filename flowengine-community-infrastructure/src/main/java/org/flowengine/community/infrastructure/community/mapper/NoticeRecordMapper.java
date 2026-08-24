package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.NoticeRecordPO;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 通知记录 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface NoticeRecordMapper extends BaseMapper<NoticeRecordPO> {

    /**
     * 根据通知ID查询记录列表
     */
    List<Map<String, Object>> selectByNoticeId(@Param("noticeId") Long noticeId);

    /**
     * 根据用户ID查询通知记录列表
     */
    List<Map<String, Object>> selectByUserId(
            @Param("userId") String userId,
            @Param("offset") int offset,
            @Param("limit") int limit);

    /**
     * 标记记录为已读
     */
    int markAsRead(@Param("id") Long id, @Param("readTime") LocalDateTime readTime);

    /**
     * 批量标记记录为已读
     */
    int batchMarkAsRead(@Param("ids") List<Long> ids, @Param("readTime") LocalDateTime readTime);
}
