package org.flowengine.asset.application.service;

import org.flowengine.asset.application.vo.BrandVO;
import org.flowengine.asset.application.vo.CategoryAttrVO;
import org.flowengine.asset.application.vo.CategoryVO;
import org.flowengine.asset.application.vo.CodeRuleVO;
import org.flowengine.asset.application.vo.LocationVO;
import org.flowengine.asset.application.vo.ModelVO;
import org.flowengine.asset.application.vo.SupplierVO;
import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.asset.domain.model.entity.Brand;
import org.flowengine.asset.domain.model.entity.CategoryAttr;
import org.flowengine.asset.domain.model.entity.CodeRule;
import org.flowengine.asset.domain.model.entity.Model;
import org.flowengine.asset.domain.model.entity.Supplier;
import org.flowengine.common.json.utils.JsonUtils;
import org.springframework.beans.BeanUtils;

import java.util.List;

/**
 * 主数据出参组装。20261219-chenweihua：ID 一律转字符串，避免雪花 ID 在浏览器丢精度。
 */
public final class MasterDataAssembler {

    private MasterDataAssembler() {
    }

    public static CategoryVO category(AssetCategory entity) {
        CategoryVO vo = new CategoryVO();
        BeanUtils.copyProperties(entity, vo, "id", "parentId");
        vo.setId(str(entity.getId()));
        vo.setParentId(str(entity.getParentId()));
        return vo;
    }

    public static CategoryAttrVO attr(CategoryAttr entity) {
        CategoryAttrVO vo = new CategoryAttrVO();
        BeanUtils.copyProperties(entity, vo, "id", "categoryId");
        vo.setId(str(entity.getId()));
        vo.setCategoryId(str(entity.getCategoryId()));
        return vo;
    }

    public static LocationVO location(AssetLocation entity) {
        LocationVO vo = new LocationVO();
        BeanUtils.copyProperties(entity, vo, "id", "parentId", "managerUserId");
        vo.setId(str(entity.getId()));
        vo.setParentId(str(entity.getParentId()));
        vo.setManagerUserId(str(entity.getManagerUserId()));
        return vo;
    }

    public static SupplierVO supplier(Supplier entity, boolean sensitive) {
        SupplierVO vo = new SupplierVO();
        BeanUtils.copyProperties(entity, vo, "id");
        vo.setId(str(entity.getId()));
        vo.setContactName(sensitive ? entity.getContactName() : null);
        vo.setContactPhone(sensitive ? entity.getContactPhone() : null);
        vo.setBankAccount(null);
        return vo;
    }

    public static BrandVO brand(Brand entity) {
        BrandVO vo = new BrandVO();
        BeanUtils.copyProperties(entity, vo, "id");
        vo.setId(str(entity.getId()));
        return vo;
    }

    public static ModelVO model(Model entity) {
        ModelVO vo = new ModelVO();
        BeanUtils.copyProperties(entity, vo, "id", "brandId");
        vo.setId(str(entity.getId()));
        vo.setBrandId(str(entity.getBrandId()));
        return vo;
    }

    public static CodeRuleVO codeRule(CodeRule rule) {
        CodeRuleVO vo = new CodeRuleVO();
        vo.setId(str(rule.getId()));
        vo.setRevision(rule.getRevision());
        vo.setSegments(rule.getSegments() == null ? List.of()
                : JsonUtils.parseArray(rule.getSegments(), Object.class));
        return vo;
    }

    public static String str(Long value) {
        return value == null ? null : String.valueOf(value);
    }
}
