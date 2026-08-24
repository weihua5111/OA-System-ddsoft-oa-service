package org.flowengine.application.oa.meeting.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 会议查询DTO
 */
public class MeetingQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 关键词搜索 */
    private String keyword;

    /** 状态 */
    private String status;

    /** 会议室ID */
    private String roomId;

    /** 开始日期 */
    private String beginBeginDate;

    /** 结束日期 */
    private String endBeginDate;

    /** 搜索用户ID */
    private String searchUserId;

    /** 搜索部门ID */
    private String searchDeptId;

    public MeetingQueryDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getRoomId() { return roomId; }
    public void setRoomId(String roomId) { this.roomId = roomId; }

    public String getBeginBeginDate() { return beginBeginDate; }
    public void setBeginBeginDate(String beginBeginDate) { this.beginBeginDate = beginBeginDate; }

    public String getEndBeginDate() { return endBeginDate; }
    public void setEndBeginDate(String endBeginDate) { this.endBeginDate = endBeginDate; }

    public String getSearchUserId() { return searchUserId; }
    public void setSearchUserId(String searchUserId) { this.searchUserId = searchUserId; }

    public String getSearchDeptId() { return searchDeptId; }
    public void setSearchDeptId(String searchDeptId) { this.searchDeptId = searchDeptId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MeetingQueryDTO that = (MeetingQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(keyword, that.keyword);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, keyword);
    }

    @Override
    public String toString() {
        return "MeetingQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", keyword='" + keyword + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}
