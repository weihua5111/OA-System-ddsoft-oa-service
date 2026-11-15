package org.flowengine.indicator.domain.model;

import lombok.Data;

/**
 * 20261115-chenweihua
 * 组织平铺行（ind_org 的领域形状，含 parentId）。契约 Org 是树形不带 parentId，
 * 应用层据此装配树与 byId 映射。
 */
@Data
public class IndOrgFlat {

    private String id;

    private String name;

    private int level;

    private String parentId;

    private int sortNo;
}