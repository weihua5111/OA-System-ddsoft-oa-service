package org.flowengine.filemanager.domain.model.filemanager.value;

import lombok.Data;

/**
 * 20261115-chenweihua：P1-10 高级筛选查询条件（全局搜索专用）。
 * 之所以引入查询对象而不是继续往 searchAllFiles 上追加参数：
 * 时间/大小区间 + 排序共 6 个新参数，逐层透传会让方法签名膨胀到 11 参，
 * 收拢成一个对象后仓储/Mapper 签名稳定，后续再加筛选维度不用改接口。
 *
 * 注意：sortField/sortOrder 仅作白名单匹配（XML 用 choose 分支），
 * 永远不以 ${} 拼进 SQL；应用层负责把非法值归一化为默认排序。
 */
@Data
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
}