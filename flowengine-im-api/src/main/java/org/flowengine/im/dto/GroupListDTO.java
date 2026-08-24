package org.flowengine.im.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Group List DTO
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GroupListDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Group list */
    private List<GroupDTO> list;

    /** Total count */
    private Long total;

    /** Page number */
    private Long pageNum;

    /** Page size */
    private Long pageSize;
}
