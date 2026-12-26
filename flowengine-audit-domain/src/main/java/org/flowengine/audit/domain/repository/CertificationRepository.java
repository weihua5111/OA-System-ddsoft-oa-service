package org.flowengine.audit.domain.repository;

import org.flowengine.audit.domain.model.entity.CertControl;
import org.flowengine.audit.domain.model.entity.Certification;

import java.util.List;

/**
 * 认证 + 认证-控制映射仓储端口（只读查询为主）。
 */
public interface CertificationRepository {

    List<Certification> listAll();

    Certification findById(String id);

    List<CertControl> listControls(String certId);
}
