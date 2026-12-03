package org.flowengine.filemanager.domain.model.filemanager.value;

/**
 * 10 高级筛选查询条件（全局搜索专用）。
 * 之所以引入查询对象而不是继续往 searchAllFiles 上追加参数：
 * 时间/大小区间 + 排序共 6 个新参数，逐层透传会让方法签名膨胀到 11 参，
 * 收拢成一个对象后仓储/Mapper 签名稳定，后续再加筛选维度不用改接口。
 *
 * <p>刻意不使用 Lombok：本类作为 default 方法的入参在 FileManagerRepository 中
 * 直接调用 setter， javac 在同一轮注解处理中无法保证 Lombok 生成的方法已可见，
 * 曾导致 "找不到 setKeyword" 的假编译错误。显式写出访问器可消除编译顺序依赖。
 *
 * <p>注意：sortField/sortOrder 仅作白名单匹配（XML 用 choose 分支），
 * 永远不以 ${} 拼进 SQL；应用层负责把非法值归一化为默认排序。
 */
public class FileSearchQuery {

    /** 关键字（文件名/描述/标签/后缀/全文检索） */
    private String keyword;

    /** 文件类型：image/video/audio/pdf/word/excel/ppt/text/zip/other 等 */
    private String fileType;

    /** 当前用户ID（ACL 过滤用，服务端注入，不信任前端） */
    private String userId;

    /** 创建时间下限，格式 yyyy-MM-dd HH:mm:ss（含），可空 */
    private String createTimeStart;

    /** 创建时间上限，格式 yyyy-MM-dd HH:mm:ss（含），可空 */
    private String createTimeEnd;

    /** 文件大小下限（字节，含），可空 */
    private Long sizeMin;

    /** 文件大小上限（字节，含），可空 */
    private Long sizeMax;

    /** 排序字段白名单：name/size/createTime，非法值按 createTime 处理 */
    private String sortField;

    /** 排序方向：asc/desc，非法值按 desc 处理 */
    private String sortOrder;

    /** 分页偏移量 */
    private int offset;

    /** 每页条数 */
    private int limit;

    public String getKeyword() {
        return keyword;
    }

    public void setKeyword(String keyword) {
        this.keyword = keyword;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getCreateTimeStart() {
        return createTimeStart;
    }

    public void setCreateTimeStart(String createTimeStart) {
        this.createTimeStart = createTimeStart;
    }

    public String getCreateTimeEnd() {
        return createTimeEnd;
    }

    public void setCreateTimeEnd(String createTimeEnd) {
        this.createTimeEnd = createTimeEnd;
    }

    public Long getSizeMin() {
        return sizeMin;
    }

    public void setSizeMin(Long sizeMin) {
        this.sizeMin = sizeMin;
    }

    public Long getSizeMax() {
        return sizeMax;
    }

    public void setSizeMax(Long sizeMax) {
        this.sizeMax = sizeMax;
    }

    public String getSortField() {
        return sortField;
    }

    public void setSortField(String sortField) {
        this.sortField = sortField;
    }

    public String getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(String sortOrder) {
        this.sortOrder = sortOrder;
    }

    public int getOffset() {
        return offset;
    }

    public void setOffset(int offset) {
        this.offset = offset;
    }

    public int getLimit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = limit;
    }
}
