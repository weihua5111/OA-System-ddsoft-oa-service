package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.Rcm;
import org.flowengine.audit.domain.model.entity.RcmItem;
import org.flowengine.audit.domain.model.entity.RcmVersion;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.model.query.RcmQuery;

import java.util.List;

/**
 * RCM 矩阵（主表 + 明细 + 发布版本）仓储端口。
 */
public interface RcmRepository {

    PageData<Rcm> page(RcmQuery query);

    Rcm findById(String id);

    Rcm findDuplicate(Integer rcmYear, String orgId, String name, String excludeId);

    void insert(Rcm rcm);

    void update(Rcm rcm);

    void softDelete(String id);

    List<RcmItem> listItems(String rcmId);

    RcmItem findItemById(String itemId);

    /** 同一 RCM 内「风险 × 控制」是否已有明细（防重复映射） */
    RcmItem findDuplicateItem(String rcmId, String riskId, String controlId, String excludeId);

    void insertItem(RcmItem item);

    void updateItem(RcmItem item);

    void softDeleteItem(String itemId);

    void deleteItemsByRcm(String rcmId);

    long countItems(String rcmId);

    long countDistinctRisks(String rcmId);

    long countItemsByRisk(String riskId);

    long countItemsByControl(String controlId);

    void insertVersion(RcmVersion version);

    List<RcmVersion> listVersions(String rcmId);

    long countByStatus(String status);
}