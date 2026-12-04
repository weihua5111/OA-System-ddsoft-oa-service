package org.flowengine.filemanager.application.filemanager.service.office;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.io.Serializable;
import java.util.List;

/**
 * OnlyOffice 转换响应 DTO
 *
 */
public class OnlyOfficeConversionResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 任务是否结束
     *
     * 20261204-chenweihua：ConvertService.ashx 的 JSON 响应里这个字段叫 {@code endConvert}
     * （实测 DS 10.0：{"fileUrl":...,"fileType":"pdf","percent":100,"endConvert":true}），
     * 不是 {@code end}。以前按 {@code end} 映射，Jackson 拿不到值 ⇒ getEnd() 恒为 null
     * ⇒ 明明转成功了也走进「转换未完成」分支。用 alias 兼容老写法，两种都认。
     */
    @JsonProperty("endConvert")
    @JsonAlias("end")
    private Boolean end;

    /**
     * 错误码
     */
    private Integer error;

    /**
     * 错误信息
     */
    private String message;

    /**
     * 下载地址（转换完成后有效）
     */
    private String fileUrl;

    /**
     * 文件大小
     */
    private Long fileSize;

    /**
     * 压缩包下载地址
     */
    private String archive;

    /**
     * 可下载的文件列表
     */
    private List<FileInfo> files;

    public Boolean getEnd() { return end; }
    public void setEnd(Boolean end) { this.end = end; }
    public Integer getError() { return error; }
    public void setError(Integer error) { this.error = error; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getFileUrl() { return fileUrl; }
    public void setFileUrl(String fileUrl) { this.fileUrl = fileUrl; }
    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
    public String getArchive() { return archive; }
    public void setArchive(String archive) { this.archive = archive; }
    public List<FileInfo> getFiles() { return files; }
    public void setFiles(List<FileInfo> files) { this.files = files; }

    public static class FileInfo implements Serializable {
        private static final long serialVersionUID = 1L;
        private String url;
        private String history;
        private Boolean converted;

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getHistory() { return history; }
        public void setHistory(String history) { this.history = history; }
        public Boolean getConverted() { return converted; }
        public void setConverted(Boolean converted) { this.converted = converted; }
    }
}
