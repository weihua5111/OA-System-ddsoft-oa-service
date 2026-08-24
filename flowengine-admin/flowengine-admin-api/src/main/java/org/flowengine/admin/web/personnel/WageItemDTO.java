package org.flowengine.admin.web.personnel;

import io.swagger.v3.oas.annotations.media.Schema;
import org.flowengine.admin.domain.model.personnel.entity.*;
import java.util.List;

/**
 * 员工薪资明细保存 DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "员工薪资明细")
public class WageItemDTO {

    @Schema(description = "薪资ID")
    private String wageId;

    @Schema(description = "员工薪资明细列表")
    private List<WageItemPO> items;

    public WageItemDTO() {}

    public String getWageId() { return wageId; }
    public void setWageId(String wageId) { this.wageId = wageId; }

    public List<WageItemPO> getItems() { return items; }
    public void setItems(List<WageItemPO> items) { this.items = items; }
}
