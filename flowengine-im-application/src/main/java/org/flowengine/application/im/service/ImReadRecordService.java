package org.flowengine.application.im.service;

import java.util.List;
import java.util.Map;

/**
 * 20260902-新增：消息已读记录服务。
 * <p>
 * 背景：{@code ImMessageApplicationServiceImpl#getMsgReadInfo} 原本直接 {@code return List.of()}，
 * 「谁读了我发的这条消息」在接口层是空的；同时已读回执只在内存里流转，应用重启即丢。
 * <p>
 * 20260902-初版只落 Redis：当时的历史表 {@code im_msg_read_record.msg_id} 是 int8，
 * 而消息主键 {@code im_message.id} 是 varchar(64)（UUID），直接写入会因类型不匹配报错；
 * 改表要动生产库结构，风险高于收益，故先用 Redis 承载（30 天 TTL，足够覆盖回执查询场景）。
 * <p>
 * 20261020-chenweihua-改为<b>落库 + Redis 缓存双写</b>：按 {@code im_message.id} 的真实类型
 * 另建新表 {@code im_message_read_receipt}（纯新增，不动任何存量表结构），
 * Redis 退化为缓存。写入时两边都写；读取时以数据库为准，数据库没有的再回退 Redis
 * （兼容迁移期仍只存在 Redis 的历史数据）。
 * 建表脚本：{@code db/migration/20261020_im_message_read_receipt.sql}。
 *
 * @author ChenWeihua, FlowEngine
 */
public interface ImReadRecordService {

    /** 已读记录保留时长：30 天（秒） */
    long READ_RECORD_TTL_SECONDS = 30L * 24 * 60 * 60;

    /**
     * 记录某条消息被某用户已读。
     * <p>
     * 按 msgId 维度记「已读人集合」，天然幂等：同一人重复标记只会覆盖读取时间，不会重复计数。
     *
     * @param msgId     消息ID
     * @param userId    读者ID
     * @param userName  读者昵称（快照，避免回执列表再查一次用户表）
     * @param avatar    读者头像（快照）
     */
    void recordRead(String msgId, String userId, String userName, String avatar);

    /**
     * 查询单条消息的已读人员列表。
     * <p>
     * 返回扁平结构，字段与前端 ReadRecord 类型一一对应：
     * {@code id / msgId / userId / userName / userAvatar / readTime}。
     */
    List<Map<String, Object>> listReaders(String msgId);

    /**
     * 批量查询多条消息的已读人员列表。
     * <p>
     * 与逐条调用 {@link #listReaders(String)} 的元素内容、元素顺序完全一致（顺序即
     * Redis Set 的返回顺序），区别是把明细读取从「每条消息每个读者一次 GET」
     * 合并为一次 MGET，用于「已读详情一次查多条消息」的场景。
     * </p>
     *
     * @param msgIds 消息ID列表
     * @return msgId → 已读人员列表（无已读人的消息对应空列表）
     */
    Map<String, List<Map<String, Object>>> listReadersBatch(List<String> msgIds);

    /** 删除某条消息的已读记录（消息撤回/删除时调用）。 */
    void remove(String msgId);
}
