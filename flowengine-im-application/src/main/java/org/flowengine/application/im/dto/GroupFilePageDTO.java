package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 群文件分页结果。
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GroupFilePageDTO {
    /** 当前页文件 */
    private List<GroupFileDTO> list;
    /** 总条数 */
    private Integer total;
    /** 页码，从 1 开始 */
    private Integer pageNo;
    /** 每页条数 */
    private Integer pageSize;
}
