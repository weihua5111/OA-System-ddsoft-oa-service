package org.flowengine.search.infrastructure.search.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 搜索分享持久化实体
 * 对应表: fe_search_share
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_search_share")
public class FeSearchSharePO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String shareUserId;
    private String shareUserName;
    private String receiveUserId;
    private String receiveUserName;
    private String title;
    private String content;
    private String sourceModule;
    private String sourceId;
    private String accessUrl;
    private String readStatus;
    private LocalDateTime readTime;
    private LocalDateTime createTime;
    private String delFlag;
}