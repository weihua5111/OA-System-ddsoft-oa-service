package org.flowengine.filemanager.application.filemanager.dto.office;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 20260405-Office 编辑器响应 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OfficeEditorResponseDTO {

    private Integer code;

    private String message;

    private OfficeEditorConfigDTO data;

    // Lombok @Data/@Getter/@Setter 手动生成
    public Integer getCode() { return code; }
    public void setCode(Integer code) { this.code = code; }
    
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    
    public OfficeEditorConfigDTO getData() { return data; }
    public void setData(OfficeEditorConfigDTO data) { this.data = data; }
    
    // Lombok @Builder 手动生成的 builder
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private Integer code;
        private String message;
        private OfficeEditorConfigDTO data;
        
        public Builder code(Integer code) { this.code = code; return this; }
        public Builder message(String message) { this.message = message; return this; }
        public Builder data(OfficeEditorConfigDTO data) { this.data = data; return this; }
        
        public OfficeEditorResponseDTO build() {
            OfficeEditorResponseDTO dto = new OfficeEditorResponseDTO();
            dto.code = this.code;
            dto.message = this.message;
            dto.data = this.data;
            return dto;
        }
    }
    
    public static OfficeEditorResponseDTO success(OfficeEditorConfigDTO data) {
        return builder().code(0).message("成功").data(data).build();
    }
    
    public static OfficeEditorResponseDTO fail(String message) {
        return builder().code(1).message(message).build();
    }
    
    @Override
    public String toString() {
        return "OfficeEditorResponseDTO{code=" + code + ", message='" + message + "', data=" + data + "}";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof OfficeEditorResponseDTO)) return false;
        OfficeEditorResponseDTO that = (OfficeEditorResponseDTO) o;
        return code != null ? code.equals(that.code) : that.code == null;
    }
    
    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}