package org.flowengine.application.oa.task.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 工作节点DTO
 *
 * @author 陈伟华
 */
public class TaskWorkNodeDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String nodeId;
    private String fullName;

    public TaskWorkNodeDTO() {}

    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TaskWorkNodeDTO that = (TaskWorkNodeDTO) o;
        return Objects.equals(nodeId, that.nodeId);
    }

    @Override
    public int hashCode() { return Objects.hash(nodeId); }

    @Override
    public String toString() { return "TaskWorkNodeDTO{nodeId='" + nodeId + "', fullName='" + fullName + "'}"; }
}
