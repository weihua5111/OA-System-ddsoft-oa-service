package org.flowengine.im.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.im.infrastructure.persistence.po.ImMessageReadReceiptPO;

import java.util.List;

/**
 * 消息已读回执 Mapper（表 im_message_read_receipt）
 *
 * <p>20261020-chenweihua-让 IM 已读回执真正落库。</p>
 *
 * <p>用注解式 SQL，与本模块 {@code ImConversationReadCursorMapper} 的写法保持一致。</p>
 *
 * @author chenweihua
 * @date 2026-10-20
 */
public interface ImMessageReadReceiptMapper extends BaseMapper<ImMessageReadReceiptPO> {

    /**
     * 查某条消息的全部已读人
     */
    @Select("SELECT id, msg_id, user_id, user_name, user_avatar, read_time, create_time "
            + "FROM im_message_read_receipt WHERE msg_id = #{msgId}")
    List<ImMessageReadReceiptPO> selectByMsgId(@Param("msgId") String msgId);

    /**
     * 批量查多条消息的已读人（一次查询，替代逐条 MGET）
     *
     * <p>20261020-chenweihua-原实现少了 IN 后面的一对括号：
     * {@code WHERE msg_id IN <foreach …>} 展开成 {@code WHERE msg_id IN ?}，
     * PostgreSQL 直接报「语法错误 在 "$1" 或附近的」⇒ 每次批量读已读回执都抛一次
     * 数据库异常，再由上层 catch 住回退 Redis。
     * 功能因为有 Redis 兜底没挂，但代价是：每次读都白跑一次失败的 SQL + 刷一条 ERROR 日志
     * （实测 10:59 一分钟内刷了几十条）。</p>
     */
    @Select({
            "<script>",
            "SELECT id, msg_id, user_id, user_name, user_avatar, read_time, create_time ",
            "FROM im_message_read_receipt WHERE msg_id IN (",
            "<foreach collection='msgIds' item='msgId' separator=','>#{msgId}</foreach>)",
            "</script>"
    })
    List<ImMessageReadReceiptPO> selectByMsgIds(@Param("msgIds") List<String> msgIds);

    /**
     * 某条消息是否已被该用户标记过已读（幂等判断）
     */
    @Select("SELECT COUNT(1) FROM im_message_read_receipt WHERE msg_id = #{msgId} AND user_id = #{userId}")
    long countByMsgIdAndUserId(@Param("msgId") String msgId, @Param("userId") Long userId);

    /**
     * 删除某条消息的全部回执（消息撤回/删除时调用）
     */
    @Delete("DELETE FROM im_message_read_receipt WHERE msg_id = #{msgId}")
    int deleteByMsgId(@Param("msgId") String msgId);
}
