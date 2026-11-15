package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndOrgFlat;

import java.util.List;

/**
 * 20261115-chenweihua
 * 组织树仓储端口。返回平铺行（含 parentId），树装配在应用层。
 */
public interface IndOrgRepository {

    /** 全部组织（按 sort_no 升序） */
    List<IndOrgFlat> findAll();
}