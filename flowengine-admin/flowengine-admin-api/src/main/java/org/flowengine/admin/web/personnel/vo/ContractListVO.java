package org.flowengine.admin.web.personnel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.personnel.entity.PersonnelContractPO;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 合同列表响应 VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "合同列表响应")
public class ContractListVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "合同列表")
    private List<PersonnelContractPO> contractList;

    @Schema(description = "总条数")
    private Long totalCount = 0L;

    @Schema(description = "当前页")
    private Integer pageNum = 1;

    @Schema(description = "每页条数")
    private Integer pageSize = 10;

    @Schema(description = "总页数")
    private Integer totalPages = 0;

    @Schema(description = "是否有下一页")
    private Boolean hasNext = false;

    @Schema(description = "是否有上一页")
    private Boolean hasPrev = false;

    public void calculatePageInfo() {
        if (totalCount == null || totalCount == 0) {
            this.totalPages = 0;
            this.hasNext = false;
            this.hasPrev = false;
            return;
        }
        this.totalPages = (int) Math.ceil((double) totalCount / pageSize);
        this.hasNext = pageNum < totalPages;
        this.hasPrev = pageNum > 1;
    }
}
