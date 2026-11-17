package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerPosImportCmd;
import org.flowengine.partner.application.cmd.PartnerPosImportParseCmd;
import org.flowengine.partner.application.dto.PartnerPosImportResultVO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;

import java.util.List;

/**
 * POS 导入记录应用服务（契约 04 卷 §4.4 / 附录 A.54，owner 档）。
 * 20261116-chenweihua：import 动作真解析 CSV（表头 sku,date,qty,amount），
 * 逐行校验错误按物理行号返回；仅支持 .csv（忽略大小写），格式不支持抛异常不改状态。
 */
public interface FePartnerPosImportService {

    PageResult<FePartnerPosImport> page(int pageNum, int pageSize, FePartnerPosImportQuery query);

    FePartnerPosImport detail(Long id);

    Long create(PartnerPosImportCmd cmd);

    void update(PartnerPosImportCmd cmd);

    void remove(List<Long> ids);

    /** 解析 CSV 内容并回写统计列/状态：{ total, success, errors } */
    PartnerPosImportResultVO importCsv(Long id, PartnerPosImportParseCmd cmd);
}