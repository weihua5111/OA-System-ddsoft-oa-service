package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * P1-5: 消息搜索分页结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageSearchPageDTO {
    private String keyword;
    private long totalCount;
    private int page;
    private int pageSize;
    private List<MessageDTO> results;
}
