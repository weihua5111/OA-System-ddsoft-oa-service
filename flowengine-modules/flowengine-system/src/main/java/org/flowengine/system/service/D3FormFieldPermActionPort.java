package org.flowengine.system.service;

import org.flowengine.system.domain.D3FormFieldPerm;

import java.util.List;
import java.util.Map;

/** 表单权限/生命周期/报表/导入导出 能力端口。 */
public interface D3FormFieldPermActionPort {

    List<D3FormFieldPerm> query(String status, String bizKey);

    Map<String, Object> save(String bizKey, String payloadJson, String requestKey, boolean aiOriginated);

    Map<String, Object> act(Long id, String action, String payloadJson);
}
