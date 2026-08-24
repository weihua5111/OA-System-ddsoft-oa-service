package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息回复内容表（对齐旧表 article_reply_content）
 * <p>
 * 与回复一对一的富文本内容（处理器格式化后的HTML），独立成表与旧结构一致。
 * 主键与回复表ID同值（由应用层编码保证）。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article_reply_content")
public class InfoArticleReplyContentPO extends CommunityBasePO {

    /** 回复正文（富文本HTML） */
    private String handlerReplyContent;
}