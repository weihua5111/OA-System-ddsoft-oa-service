package org.flowengine.im.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Message List DTO
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageListDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Message list */
    private List<MessageDTO> list;

    /** Total count */
    private Long total;

    /** Has more messages */
    private Boolean hasMore;

    /** Page number */
    private Long pageNum;

    /** Page size */
    private Long pageSize;
}
