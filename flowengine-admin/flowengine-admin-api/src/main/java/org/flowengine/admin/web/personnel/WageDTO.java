package org.flowengine.admin.web.personnel;

import io.swagger.v3.oas.annotations.media.Schema;
import org.flowengine.admin.domain.model.personnel.entity.*;
import java.util.List;

/**
 * 员工薪资单保存 DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "员工薪资单")
public class WageDTO {

    @Schema(description = "员工薪资单")
    private WagePO wage;

    @Schema(description = "员工薪资明细列表")
    private List<WageItemPO> items;

    public WageDTO() {}

    public WagePO getWage() { return wage; }
    public void setWage(WagePO wage) { this.wage = wage; }

    public List<WageItemPO> getItems() { return items; }
    public void setItems(List<WageItemPO> items) { this.items = items; }
}
