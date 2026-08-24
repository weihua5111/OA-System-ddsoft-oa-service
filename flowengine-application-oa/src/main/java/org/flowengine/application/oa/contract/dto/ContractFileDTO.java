package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同文件DTO
 *
 * @author 陈伟华
 */
public class ContractFileDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String fileName;
    private String filePath;

    public ContractFileDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractFileDTO that = (ContractFileDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "ContractFileDTO{id='" + id + "', fileName='" + fileName + "'}"; }
}
