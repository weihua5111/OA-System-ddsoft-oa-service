package org.flowengine.infrastructure.asset.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_asset_supplier")
public class SupplierPO extends AssetBasePO {

    private String supplierCode;
    private String supplierName;
    private String creditCode;
    private String supplierType;
    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String isMaintProvider;
    private String serviceLevel;
    private String bankAccount;
    private String status;
    private String remark;
}
