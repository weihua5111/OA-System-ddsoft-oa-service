package org.flowengine.system.service;

import org.flowengine.system.domain.D3OfficeDocument;

import java.util.List;
import java.util.Map;

/** OA Office/OnlyOffice 文档/表格/演示/版本 能力端口。 */
public interface D3OfficeDocumentActionPort {

    List<D3OfficeDocument> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
