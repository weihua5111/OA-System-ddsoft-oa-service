package org.flowengine.asset.application.dto;


/** DCIM 四级空间节点 写操作入参；record 只做入参，不带业务行为。 */
public record DcimSpaceNodeSaveDTO(String nodeName, String nodeType, Long parentId, Long rackId, String remark) {
}
