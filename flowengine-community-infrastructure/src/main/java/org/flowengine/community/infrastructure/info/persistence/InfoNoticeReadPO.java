package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 全员公告已读明细表
 * <p>
 * 只对 target_user_id 为空的全员公告生效：一条公告一行、每个阅读用户一行，
 * 已读判定与已读人数都以本表为准。个人消息（target_user_id 有值）本身就是一人一行，
 * 已读状态直接放在 info_notice.is_read，不再往本表冗余一份。
 * <p>
 * 不继承 CommunityBasePO：本表没有 create_by、update_by、update_time、del_flag
 * （口径同 {@link InfoArticleReadPO}），已读时间一律用 read_time。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_notice_read")
public class InfoNoticeReadPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 公告ID（info_notice.id，同为 bigint，不存在 varchar/bigint 绑定问题） */
    private Long noticeId;

    /** 阅读用户ID */
    private String userId;

    /** 阅读时间 */
    private LocalDateTime readTime;
}
