package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.flowengine.admin.domain.model.personnel.entity.PersonnelContractPO;
import org.flowengine.admin.domain.model.personnel.entity.WageItemPO;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 合同签署请求 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "合同签署请求")
public class ContractSignDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "合同ID", required = true)
    @NotBlank(message = "合同ID不能为空")
    private String contractId;

    @Schema(description = "签署人ID")
    private String signBy;

    @Schema(description = "签署人姓名")
    private String signByName;

    @Schema(description = "签名图片Base64")
    private String signature;

    @Schema(description = "签署时间")
    private String signTime;

    @Schema(description = "签署地点")
    private String signLocation;

    @Schema(description = "签署备注")
    private String remark;
}
