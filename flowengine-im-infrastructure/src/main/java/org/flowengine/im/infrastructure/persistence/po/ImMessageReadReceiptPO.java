package org.flowengine.im.infrastructure.persistence.po;


import org.flowengine.im.domain.model.row.ImMessageReadReceipt;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 消息已读回执持久化对象（表 im_message_read_receipt）
 *
 * <p> IM 已读回执真正落库。</p>
 *
 * <p>背景：{@code ImReadRecordService} 的回执原先只存 Redis（30 天 TTL），
 * 应用重启/Redis 丢数据后「谁读了我发的消息」就查不到了。
 * 原作者当时没落库的原因是历史表 {@code im_msg_read_record.msg_id} 是 int8，
 * 而 {@code im_message.id} 是 varchar(64)，类型不兼容且改表要动生产库结构。
 * 本次改为按真实类型另建新表，纯新增、不动存量表结构。</p>
 *
 * <p>对应建表脚本：{@code db/migration/20261020_im_message_read_receipt.sql}</p>
 *
 */
@Getter
@Setter
@TableName("im_message_read_receipt")
public class ImMessageReadReceiptPO implements ImMessageReadReceipt {

    /**
     * 主键（数据库序列自增，与 ec_* 系列保持一致）
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 消息ID，对应 im_message.id（varchar64，雪花/UUID 字符串）
     */
    private String msgId;

    /**
     * 读者用户ID（对应 sys_user.user_id）
     */
    private Long userId;

    /**
     * 读者昵称快照（避免回执列表再查一次用户表）
     */
    private String userName;

    /**
     * 读者头像快照
     */
    private String userAvatar;

    /**
     * 阅读时间
     */
    private LocalDateTime readTime;

    /**
     * 记录创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
