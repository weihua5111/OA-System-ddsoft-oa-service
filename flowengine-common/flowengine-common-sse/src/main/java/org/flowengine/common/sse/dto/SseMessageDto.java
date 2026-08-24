package org.flowengine.common.sse.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * SSE消息传输对象
 *
 * @author 陈伟华
 */
@Data
public class SseMessageDto implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 消息内容
     */
    private String message;

    /**
     * 目标用户ID列表
     */
    private List<Long> userIds;

    /**
     * 消息类型
     */
    private String type = "message";

    /**
     * 额外数据
     */
    private Object data;
}
