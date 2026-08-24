package org.flowengine.im.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Session List DTO
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SessionListDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Session list */
    private List<SessionDTO> list;

    /** Total count */
    private Long total;

    /** Page number */
    private Long pageNum;

    /** Page size */
    private Long pageSize;
}
