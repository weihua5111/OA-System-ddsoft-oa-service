package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 笔记列表响应对象。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteListRespDTO {

    private List<NoteDTO> data;
    private Long total;
    private Integer pageNo;
    private Integer pageSize;
}
